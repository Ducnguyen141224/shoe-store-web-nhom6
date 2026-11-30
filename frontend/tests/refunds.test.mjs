import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { test } from "node:test";
import vm from "node:vm";
import ts from "typescript";

async function client(reply = { bankAccountProvided: true }, status = 200) {
  const requests = [];
  const context = vm.createContext({ FormData, Headers, Response, Event, window: { dispatchEvent() {} }, fetch: async (url, init = {}) => {
    requests.push({ url, ...init });
    return url.endsWith("/auth/csrf") ? Response.json({ headerName: "X-CSRF-TOKEN", token: "test" }) : Response.json(reply, { status });
  } });
  const cache = new Map();
  async function load(name) {
    if (cache.has(name)) return cache.get(name);
    const source = await readFile(new URL(`../src/services/${name}.ts`, import.meta.url), "utf8");
    const { outputText } = ts.transpileModule(source, { compilerOptions: { module: ts.ModuleKind.ESNext, target: ts.ScriptTarget.ES2022 } });
    const module = new vm.SourceTextModule(outputText, { context, initializeImportMeta(meta) { meta.env = { VITE_API_URL: "/test-api" }; } });
    cache.set(name, module);
    await module.link(specifier => { if (specifier === "@/services/http") return load("http"); throw new Error(specifier); });
    return module;
  }
  const module = await load("refunds"); await module.evaluate();
  return { api: module.namespace.refundApi, requests };
}

test("bank account submission keeps leading zeros and sends only allowed fields with CSRF", async () => {
  const { api, requests } = await client();
  await api.saveBankAccount("41", { bankName: " Ngân hàng kiểm thử ", accountNumber: "0000 123456", accountHolder: " KHACH KIEM THU ", version: 3, userId: 99, amount: "999999", status: "COMPLETED" });
  assert.equal(requests[1].url, "/test-api/me/refunds/41/bank-account");
  assert.equal(requests[1].method, "PATCH");
  assert.equal(requests[1].headers.get("X-CSRF-TOKEN"), "test");
  assert.deepEqual(JSON.parse(requests[1].body), { bankName: "Ngân hàng kiểm thử", accountNumber: "0000123456", accountHolder: "KHACH KIEM THU", version: 3 });
});
test("bank account validation errors remain available to the form", async () => {
  const { api } = await client({ code: "VALIDATION_FAILED", detail: "Dữ liệu không hợp lệ.", fieldErrors: { accountNumber: "Số tài khoản không hợp lệ." } }, 400);
  await assert.rejects(api.saveBankAccount(41, { bankName: "A", accountNumber: "123", accountHolder: "B", version: 0 }), error => error.status === 400 && error.fieldErrors.accountNumber === "Số tài khoản không hợp lệ.");
});
test("conflict is surfaced instead of silently retrying with a newer version", async () => {
  const { api, requests } = await client({ code: "STALE_REFUND", detail: "Thông tin khoản hoàn đã thay đổi." }, 409);
  await assert.rejects(api.saveBankAccount(41, { bankName: "Ngân hàng", accountNumber: "00001234", accountHolder: "KHACH", version: 0 }), error => error.status === 409 && error.code === "STALE_REFUND");
  assert.equal(requests.length, 2);
});
