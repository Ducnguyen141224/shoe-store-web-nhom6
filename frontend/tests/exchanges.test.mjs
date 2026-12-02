import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { test } from "node:test";
import vm from "node:vm";
import ts from "typescript";

async function load(path, context, linker = () => { throw new Error("Unexpected import"); }) {
  const source = await readFile(new URL(path, import.meta.url), "utf8");
  const { outputText } = ts.transpileModule(source, { compilerOptions: { module: ts.ModuleKind.ESNext, target: ts.ScriptTarget.ES2022 } });
  const module = new vm.SourceTextModule(outputText, { context, initializeImportMeta(meta) { meta.env = { VITE_API_URL: "/test-api" }; } });
  await module.link(linker);
  return module;
}

test("partial exchanges keep original and each received size separately selectable", async () => {
  const module = await load("../src/lib/exchange-lines.ts", vm.createContext({}));
  await module.evaluate();
  const original = { id: "10", quantity: 3, colorName: "Đen", sizeLabel: "39" };
  const lines = module.namespace.exchangeLines([original], [
    { orderItemId: "10", sourceExchangeId: null, color: "Đen", size: "39", remainingQuantity: 1 },
    { orderItemId: "10", sourceExchangeId: "20", color: "Đen", size: "40", remainingQuantity: 1 },
    { orderItemId: "10", sourceExchangeId: "21", color: "Trắng", size: "41", remainingQuantity: 1 },
    { orderItemId: "10", sourceExchangeId: "22", remainingQuantity: 0 },
    { orderItemId: "999", sourceExchangeId: "23", remainingQuantity: 1 },
  ]);
  assert.deepEqual(Array.from(lines, line => [line.selectionId, line.id, line.sizeLabel, line.quantity]), [
    ["10", "10", "39", 1], ["exchange:20", "10", "40", 1], ["exchange:21", "10", "41", 1],
  ]);
  assert.equal(original.quantity, 3);
  assert.equal(original.sizeLabel, "39");
});

test("receipt sends owner version with CSRF and repeat selection passes source receipt", async () => {
  const requests = [];
  const context = vm.createContext({ FormData, Headers, Response, Event, URLSearchParams, window: { dispatchEvent() {} }, fetch: async (url, init = {}) => {
    requests.push({ url, ...init });
    return Response.json(url.endsWith("/auth/csrf") ? { headerName: "X-CSRF-TOKEN", token: "test-token" } : {});
  } });
  const cache = new Map();
  async function service(name) {
    if (cache.has(name)) return cache.get(name);
    const module = await load(`../src/services/${name}.ts`, context, async specifier => {
      if (specifier === "@tanstack/react-query") return new vm.SyntheticModule(["useQuery"], function () { this.setExport("useQuery", () => {}); }, { context });
      if (specifier === "@/lib/product-images") return new vm.SyntheticModule(["imagesForColor"], function () { this.setExport("imagesForColor", () => []); }, { context });
      return service(specifier.split("/").at(-1));
    });
    cache.set(name, module);
    return module;
  }
  const module = await service("exchanges"); await module.evaluate();
  await module.namespace.exchangesApi.received({ id: "32", version: 4 });
  const receipt = requests.find(request => request.url.endsWith("/32/received"));
  assert.equal(receipt.method, "POST");
  assert.equal(receipt.headers.get("X-CSRF-TOKEN"), "test-token");
  assert.deepEqual(JSON.parse(receipt.body), { version: 4 });
  await module.namespace.exchangesApi.options("10", "32");
  assert.equal(requests.at(-1).url, "/test-api/me/order-items/10/exchange-options?sourceExchangeId=32");
  await module.namespace.exchangesApi.confirmOutboundPickup("32", 5);
  const pickup = requests.find(request => request.url.endsWith("/admin/exchanges/32/confirm-pickup"));
  assert.equal(pickup.method, "POST");
  assert.equal(pickup.headers.get("X-CSRF-TOKEN"), "test-token");
  assert.deepEqual(JSON.parse(pickup.body), { note: "", version: 5 });
  await module.namespace.exchangesApi.confirmOutboundDelivered("32", 6);
  const delivered = requests.find(request => request.url.endsWith("/admin/exchanges/32/confirm-delivered"));
  assert.equal(delivered.method, "POST");
  assert.equal(delivered.headers.get("X-CSRF-TOKEN"), "test-token");
  assert.deepEqual(JSON.parse(delivered.body), { note: "", version: 6 });
});
