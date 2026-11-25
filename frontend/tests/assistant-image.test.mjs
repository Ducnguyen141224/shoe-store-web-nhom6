import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { test } from "node:test";
import vm from "node:vm";
import ts from "typescript";

// Run the actual TS API adapter and HTTP/CSRF client with a fake network boundary.
// No browser, API server, provider credentials or extra test dependencies are required.
async function client(reply = { reply: "Kết quả", products: [], retrievalStatus: "NO_MATCH", revision: 1 }, status = 200) {
  const requests = [];
  const context = vm.createContext({
    File, FormData, Headers, Response, Event,
    window: { dispatchEvent() {} },
    fetch: async (url, init = {}) => {
      requests.push({ url, ...init });
      return Response.json(url.endsWith("/auth/csrf")
        ? { headerName: "X-CSRF-TOKEN", token: "test-csrf" } : reply,
      { status: url.endsWith("/auth/csrf") ? 200 : status });
    },
  });
  const modules = new Map();
  async function load(name) {
    if (modules.has(name)) return modules.get(name);
    const source = await readFile(new URL(`../src/services/${name}.ts`, import.meta.url), "utf8");
    const { outputText } = ts.transpileModule(source, { compilerOptions: { module: ts.ModuleKind.ESNext, target: ts.ScriptTarget.ES2022 } });
    const module = new vm.SourceTextModule(outputText, {
      context, identifier: name,
      initializeImportMeta(meta) { meta.env = { VITE_API_URL: "/configured-api" }; },
    });
    modules.set(name, module);
    await module.link(specifier => {
      assert.equal(specifier, "@/services/http");
      return load("http");
    });
    return module;
  }
  const module = await load("assistant");
  await module.evaluate();
  return { api: module.namespace, requests };
}

function request(extra = {}) {
  return { message: "size 42 dưới 1 triệu", history: [], revision: 0, signal: new AbortController().signal, ...extra };
}
function image(type = "image/png", content = "image bytes") {
  return new File([content], `shoe.${type.split("/")[1]}`, { type });
}

test("image upload uses configured API base, multipart, CSRF, exact bytes and revision zero", async () => {
  const { api, requests } = await client();
  const input = request({ image: image() });
  await api.sendAssistantMessage(input);
  assert.equal(requests.length, 2);
  const upload = requests[1];
  assert.equal(upload.url, "/configured-api/assistant/search/image");
  assert.equal(upload.credentials, "include");
  assert.equal(upload.signal, input.signal);
  assert.equal(upload.headers.get("X-CSRF-TOKEN"), "test-csrf");
  assert.equal(upload.headers.get("Content-Type"), null); // fetch must generate the multipart boundary.
  const actual = new Request("https://test.invalid", upload);
  assert.match(actual.headers.get("Content-Type"), /^multipart\/form-data; boundary=/);
  const form = await actual.formData();
  assert.equal(form.get("message"), input.message);
  assert.equal(form.get("revision"), "0");
  assert.equal(form.get("image").type, "image/png");
  assert.equal(await form.get("image").text(), "image bytes");
});

test("image-only search supports JPEG and WebP without a caption or revision", async () => {
  for (const type of ["image/jpeg", "image/webp"]) {
    const { api, requests } = await client();
    await api.sendAssistantMessage(request({ message: "", revision: undefined, image: image(type) }));
    const body = requests[1].body;
    assert.equal(body.get("message"), "");
    assert.equal(body.has("revision"), false);
    assert.equal(body.get("image").type, type);
  }
});

test("ordinary follow-up chat remains JSON and uses the updated conversation revision", async () => {
  const { api, requests } = await client();
  await api.sendAssistantMessage(request({ image: image() }));
  await api.sendAssistantMessage(request({ message: "Lấy đôi đầu tiên", revision: 1 }));
  const followup = requests[2];
  assert.equal(followup.url, "/configured-api/assistant/chat");
  assert.equal(followup.headers.get("Content-Type"), "application/json");
  assert.deepEqual(JSON.parse(followup.body), { message: "Lấy đôi đầu tiên", revision: 1 });
  assert.equal(followup.headers.get("X-CSRF-TOKEN"), "test-csrf");
});

test("outfit photos use the private upload endpoint and retain their key in ordinary chat", async () => {
  const photoKey = "00000000-0000-0000-0000-000000000001.png";
  const { api, requests } = await client({ key: photoKey, reply: "Gợi ý phối đồ", revision: 1 });
  const uploaded = await api.uploadAssistantOutfitImage(image());
  assert.equal(requests[1].url, "/configured-api/assistant/outfit-images");
  assert.equal(requests[1].headers.get("X-CSRF-TOKEN"), "test-csrf");
  await api.sendAssistantMessage(request({ message: "Phối cùng outfit này", outfitImageId: uploaded.key }));
  assert.equal(requests[2].url, "/configured-api/assistant/chat");
  assert.deepEqual(JSON.parse(requests[2].body), {
    message: "Phối cùng outfit này", revision: 0, outfitImageId: photoKey,
  });
});

test("unsupported, empty and oversized files are rejected before any network call", async () => {
  for (const file of [image("image/svg+xml"), image("image/png", ""), image("image/jpeg", new Uint8Array(8 * 1024 * 1024 + 1))]) {
    const { api, requests } = await client();
    await assert.rejects(api.sendAssistantMessage(request({ image: file })));
    assert.equal(requests.length, 0);
  }
});

test("provider errors and stale-conversation errors keep their actionable status and code", async () => {
  for (const [status, code] of [[503, "IMAGE_ANALYSIS_UNAVAILABLE"], [409, "ASSISTANT_CHANGED"]]) {
    const { api } = await client({ code, detail: "Vui lòng thử lại" }, status);
    await assert.rejects(api.sendAssistantMessage(request({ image: image() })), error =>
      error.status === status && error.code === code && error.message === "Vui lòng thử lại");
  }
});

test("an empty assistant reply is rejected instead of displaying a successful blank result", async () => {
  const { api } = await client({ reply: " " });
  await assert.rejects(api.sendAssistantMessage(request({ image: image() })), /chưa trả về/);
});

test("jfif and webp files with empty browser MIME type pass client validation while unknown extensions fail", async () => {
  for (const name of ["shoe.jfif", "shoe.webp"]) {
    const { api, requests } = await client();
    const file = new File(["image bytes"], name, { type: "" });
    await api.sendAssistantMessage(request({ message: "", image: file }));
    assert.equal(requests.length, 2);
  }
  const { api, requests } = await client();
  const bad = new File(["image bytes"], "shoe.bmp", { type: "" });
  await assert.rejects(api.sendAssistantMessage(request({ message: "", image: bad })), /Chỉ nhận ảnh/);
  assert.equal(requests.length, 0);
});
