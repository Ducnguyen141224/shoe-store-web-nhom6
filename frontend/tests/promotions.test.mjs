import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { test } from "node:test";
import vm from "node:vm";
import ts from "typescript";

const source = await readFile(new URL("../src/lib/promotions.ts", import.meta.url), "utf8");
const { outputText } = ts.transpileModule(source, { compilerOptions: { module: ts.ModuleKind.ESNext, target: ts.ScriptTarget.ES2022 } });
const module = new vm.SourceTextModule(outputText);
await module.link(() => { throw new Error("Unexpected runtime import"); });
await module.evaluate();
const { promotionPrice, promotionEndIn, localDateTime } = module.namespace;

test("price preview rounds percentage discounts like checkout HALF_UP", () => {
  assert.equal(promotionPrice("500000", "PERCENT", "20"), 400000);
  assert.equal(promotionPrice("100005", "PERCENT", "10"), 90004);
  assert.equal(promotionPrice("299999", "PERCENT", "15"), 254999);
});
test("fixed discount applies to each product and cannot make a product free", () => {
  assert.equal(promotionPrice("500000", "FIXED", "50000"), 450000);
  assert.equal(promotionPrice("50000", "FIXED", "50000"), null);
  assert.equal(promotionPrice("30000", "FIXED", "50000"), null);
});
test("small percentage-discounted prices stay at least one dong", () => {
  assert.equal(promotionPrice("1", "PERCENT", "99"), 1);
  assert.equal(promotionPrice("9", "PERCENT", "99"), 1);
});
test("missing prices and invalid discount values have no usable preview", () => {
  for (const value of ["", "0", "-1", "100", "10.5", "oops"]) assert.equal(promotionPrice("500000", "PERCENT", value), null);
  for (const price of [null, "0", "oops"]) assert.equal(promotionPrice(price, "PERCENT", "10"), null);
});
test("duration shortcuts end on the selected local day including month and year changes", () => {
  assert.equal(promotionEndIn(7, new Date(2026, 11, 1, 10, 30)), "2026-12-08T23:59");
  assert.equal(promotionEndIn(14, new Date(2026, 11, 30, 10, 30)), "2027-01-13T23:59");
});
test("saved UTC schedules round-trip through local datetime inputs", () => {
  const date = new Date(2026, 11, 1, 14, 25);
  assert.equal(new Date(localDateTime(date.toISOString())).getTime(), date.getTime());
  assert.equal(localDateTime(null), "");
  assert.equal(localDateTime("bad date"), "");
});
