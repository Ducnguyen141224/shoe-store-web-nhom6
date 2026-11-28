import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { test } from "node:test";
import vm from "node:vm";
import ts from "typescript";

async function client(reply = { id: "41", status: "ACTIVE" }, status = 201) {
  const requests = [];
  const context = vm.createContext({
    FormData, Headers, Response, Event,
    window: { dispatchEvent() {} },
    fetch: async (url, init = {}) => {
      requests.push({ url, ...init });
      if (url.endsWith("/auth/csrf")) return Response.json({ headerName: "X-CSRF-TOKEN", token: "csrf" });
      // Match the strict create contract of StaffDtos.Create on the server.
      if (init.method === "POST" && url.endsWith("/admin/staff")) {
        const fields = Object.keys(JSON.parse(init.body));
        if (fields.some(key => !["fullName", "email", "phone", "password"].includes(key)))
          return Response.json({ code: "INVALID_INPUT", detail: "Tham số hoặc nội dung yêu cầu không hợp lệ." }, { status: 400 });
      }
      return Response.json(reply, { status });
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
      if (specifier === "@/services/http") return load("http");
      if (specifier === "@/services/catalog") return load("catalog");
      // Catalog hooks/image helpers are not invoked by the staff API adapter.
      const exports = specifier === "@tanstack/react-query" ? ["useQuery"] : ["imagesForColor"];
      return new vm.SyntheticModule(exports, function () {
        for (const name of exports) this.setExport(name, () => { throw new Error("Unexpected catalog helper call"); });
      }, { context });
    });
    return module;
  }
  const module = await load("staff");
  await module.evaluate();
  return { api: module.namespace.staffApi, requests };
}

const form = { fullName: "Nhân viên thử", email: "staff@example.invalid", phone: "0390000000", password: "Staff@Test2026", status: "ACTIVE" };

test("creating staff accepts the real form state without sending status or account metadata", async () => {
  const { api, requests } = await client();
  await api.create({ ...form, id: "old-id", version: 3 });
  const request = requests[1];
  assert.equal(request.url, "/configured-api/admin/staff");
  assert.equal(request.headers.get("X-CSRF-TOKEN"), "csrf");
  assert.deepEqual(JSON.parse(request.body), {
    fullName: form.fullName, email: form.email, phone: form.phone, password: form.password,
  });
});

test("editing staff submits profile, status and current version without a password", async () => {
  const { api, requests } = await client({}, 200);
  await api.update({ id: "41", version: 3 }, { ...form, status: "LOCKED" });
  assert.equal(requests[1].method, "PATCH");
  assert.deepEqual(JSON.parse(requests[1].body), { fullName: form.fullName, phone: form.phone, status: "LOCKED", version: 3 });
});

test("validation failures retain field-specific messages for the form", async () => {
  const { api } = await client({ code: "VALIDATION_FAILED", detail: "Dữ liệu không hợp lệ.", fieldErrors: { phone: "Số điện thoại không hợp lệ." } }, 400);
  await assert.rejects(api.create(form), error => error.fieldErrors.phone === "Số điện thoại không hợp lệ.");
});
