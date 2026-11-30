import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { test } from "node:test";
import vm from "node:vm";
import ts from "typescript";

const source = await readFile(new URL("../src/lib/product-defaults.ts", import.meta.url), "utf8");
const { outputText } = ts.transpileModule(source, { compilerOptions: { module: ts.ModuleKind.ESNext, target: ts.ScriptTarget.ES2022 } });
const module = new vm.SourceTextModule(outputText);
await module.link(() => { throw new Error("Unexpected runtime import"); });
await module.evaluate();
const { suggestedSku, nextVariantOptions, suggestedDescription } = module.namespace;
const colors = [{ id: 1, code: "BLACK", active: true }, { id: 2, code: "WHITE", active: true }, { id: 3, code: "RED", active: false }];
const sizes = [{ id: 1, code: "EU40", active: true }, { id: 2, code: "EU41", active: true }, { id: 3, code: "EU42", active: false }];
const attributes = { colors, sizes };
const variant = (color, size, active = true) => ({ color: colors[color], size: sizes[size], active });
const options = (...args) => JSON.parse(JSON.stringify(nextVariantOptions(...args)));

test("suggested SKU identifies product color and size", () => {
  assert.equal(suggestedSku("svl-000010", colors[0], sizes[0]), "SVL-000010-BLACK-EU40");
  assert.notEqual(suggestedSku("SVL-10", colors[0], sizes[0]), suggestedSku("SVL-10", colors[0], sizes[1]));
});
test("long SKU remains valid and distinct even when attribute names share a long prefix", () => {
  const product = "P".repeat(64), color = { id: 123, code: "C".repeat(32) }, size = { id: 456, code: "S".repeat(32) };
  const sku = suggestedSku(product, color, size);
  assert.ok(sku.length <= 100);
  assert.match(sku, /^[A-Z0-9_-]+$/);
  assert.notEqual(sku, suggestedSku(product, { ...color, id: 124 }, size));
});
test("initial selection skips inactive attributes and existing combinations including hidden ones", () => {
  assert.deepEqual(options(attributes, [variant(0, 0, false)]), { colorId: "1", sizeId: "2" });
  assert.deepEqual(options(attributes, [variant(0, 0), variant(0, 1)]), { colorId: "2", sizeId: "1" });
});
test("next selection prefers the color just added while there are unused sizes", () => {
  assert.deepEqual(options(attributes, [variant(1, 0)], "2"), { colorId: "2", sizeId: "2" });
});
test("no unused combinations returns empty fields instead of selecting duplicates", () => {
  assert.deepEqual(options(attributes, [variant(0, 0), variant(0, 1), variant(1, 0), variant(1, 1)]), { colorId: "", sizeId: "" });
});
test("description only uses supplied product facts", () => {
  assert.equal(suggestedDescription("Giày A", "Thể thao", "FEMALE", "Vải"), "Giày A thuộc danh mục Thể thao, dành cho nữ. Chất liệu: Vải.");
  assert.equal(suggestedDescription("Giày A", "", "UNISEX", ""), "Giày A, dành cho nam và nữ.");
  assert.equal(suggestedDescription("", "Thể thao", "MALE", "Vải"), "");
});
