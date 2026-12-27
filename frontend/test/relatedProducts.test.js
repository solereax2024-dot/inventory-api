import test from "node:test";
import assert from "node:assert/strict";
import { rankRelatedProducts, relatedCatalogPaths } from "../src/utils/relatedProducts.js";

const product = {
  id: 1,
  brand: "Nike & Co",
  category: "SHOES",
  department: "MEN",
  colorwayDetails: { RED: { category: "APPAREL", department: "WOMEN", productType: "SHIRT" } }
};

test("related queries are bounded, encoded, and use the selected colorway", () => {
  const paths = relatedCatalogPaths(product, "red");
  assert.equal(paths.length, 4);
  const queries = paths.map((path) => new URL(path, "https://example.test").searchParams);
  assert.equal(queries[0].get("brand"), "Nike & Co");
  assert.equal(queries[1].get("category"), "APPAREL");
  assert.equal(queries[2].get("department"), "WOMEN");
  assert.equal(queries[3].get("productType"), "SHIRT");
  assert.ok(queries.every((query) => query.get("pageSize") === "24"));
  assert.deepEqual(relatedCatalogPaths({}, "DEFAULT"), []);
});

test("ranking excludes the product, removes duplicates and prioritizes matching attributes", () => {
  const brand = { id: 2, name: "Brand", brand: "nike & co" };
  const category = { id: 3, name: "Category", category: "APPAREL", department: "WOMEN" };
  const results = rankRelatedProducts(product, "RED", [product, category, brand, brand, { id: 4, name: "Other" }]);
  assert.deepEqual(results.map((entry) => entry.product.id), [2, 3]);
  assert.deepEqual(results[0].reasons, ["Same brand"]);
  assert.deepEqual(results[1].reasons, ["Same category", "Same sizing"]);
});

test("ranking uses a summary's primary colorway and returns at most eight results", () => {
  const candidates = Array.from({ length: 10 }, (_, index) => ({
    id: index + 2,
    name: `Product ${index}`,
    primaryColorway: "BLUE",
    colorwayDetails: { BLUE: { category: "APPAREL" } }
  }));
  const results = rankRelatedProducts(product, "RED", candidates);
  assert.equal(results.length, 8);
  assert.ok(results.every((entry) => entry.reasons.includes("Same category")));
  assert.deepEqual(rankRelatedProducts(null, "RED", candidates), []);
});
