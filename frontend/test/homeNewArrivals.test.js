import test from "node:test";
import assert from "node:assert/strict";
import { selectNewArrivalColorways } from "../src/utils/homeNewArrivals.js";

test("renders only explicitly selected product colorways and preserves selection order", () => {
  const products = [
    { id: 2, primaryColorway: "BLACK", colorways: ["BLACK", "WHITE", "BLUE"] },
    { id: 1, mainColor: "RED", colorways: ["RED", "BLUE"] },
  ];
  const result = selectNewArrivalColorways(products, [
    { productId: 2, colorway: "WHITE" },
    { productId: 1, colorway: "BLUE" },
    { productId: 2, colorway: "BLACK" },
  ]);
  assert.deepEqual(result.map(({ id, primaryColorway }) => [id, primaryColorway]), [
    [2, "WHITE"], [1, "BLUE"], [2, "BLACK"],
  ]);
  assert.deepEqual(products[0].colorways, ["BLACK", "WHITE", "BLUE"]);
});

test("does not expand legacy product-only picks to every colorway", () => {
  const result = selectNewArrivalColorways([
    { id: 1, mainColor: "BLACK", colorways: ["BLACK", "WHITE", "BLUE"] },
    { id: 2 },
  ], null);
  assert.deepEqual(result.map((product) => product.primaryColorway), ["BLACK", "DEFAULT"]);
});

test("skips missing products in stale saved selections", () => {
  assert.deepEqual(selectNewArrivalColorways([], [{ productId: 1, colorway: "WHITE" }]), []);
});
