import test from "node:test";
import assert from "node:assert/strict";
import { expandNewArrivalColorways } from "../src/utils/homeNewArrivals.js";

test("expands each selected product in order and deduplicates normalized colorways", () => {
  const products = [
    { id: 2, primaryColorway: "black", colorways: ["DEFAULT", " Black ", "WHITE", "white"] },
    { id: 1, mainColor: "red", colorways: ["BLUE"] },
  ];
  const result = expandNewArrivalColorways(products);
  assert.deepEqual(result.map(({ id, primaryColorway }) => [id, primaryColorway]), [
    [2, "BLACK"], [2, "WHITE"], [1, "BLUE"], [1, "RED"],
  ]);
  assert.equal(products[0].primaryColorway, "black");
});

test("retains a single default card when a product has no named colorways", () => {
  assert.deepEqual(expandNewArrivalColorways([{ id: 1 }]).map((p) => p.primaryColorway), ["DEFAULT"]);
  assert.deepEqual(expandNewArrivalColorways([]), []);
});
