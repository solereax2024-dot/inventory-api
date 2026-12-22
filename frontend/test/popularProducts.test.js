import test from "node:test";
import assert from "node:assert/strict";
import { toAvailablePopularProduct } from "../src/utils/popularProducts.js";

const topItem = { hasColorwayKey: true, colorwayKey: "black", uniqueViews: 42 };

test("popular rotation includes only distinct available colorways", () => {
  const product = {
    id: 1,
    stocks: [
      { colorway: "black", quantity: 0 },
      { colorway: " white ", quantity: 1 },
      { colorway: "WHITE", quantity: 2 },
      { colorway: "red", quantity: 3 },
      { colorway: "blue", quantity: -1 }
    ],
    colorwayImages: { BLACK: "black.jpg", WHITE: "white.jpg", RED: "red.jpg" }
  };
  const result = toAvailablePopularProduct(product, topItem);
  assert.deepEqual(result.colorways, ["WHITE", "RED"]);
  assert.equal(result._popularColorway, "WHITE");
  assert.equal(result._popularUsesExactColorway, false);
  assert.equal(result._popularUniqueViews, 42);
  assert.equal(product.colorways, undefined);
});

test("popular rotation keeps an in-stock preferred colorway", () => {
  const result = toAvailablePopularProduct({
    stocks: [{ colorway: "BLACK", quantity: 0 }, { colorway: "black", quantity: 1 }, { colorway: "WHITE", quantity: 1 }],
    colorwayImages: { BLACK: "black.jpg", WHITE: "white.jpg" }
  }, topItem);
  assert.equal(result._popularColorway, "BLACK");
  assert.equal(result._popularUsesExactColorway, true);
});

test("fully sold-out products and products without stock data are omitted", () => {
  assert.equal(toAvailablePopularProduct({ stocks: [{ colorway: "BLACK", quantity: 0 }], imageUrl: "shoe.jpg" }, topItem), null);
  assert.equal(toAvailablePopularProduct({ stocks: [], imageUrl: "shoe.jpg" }, topItem), null);
  assert.equal(toAvailablePopularProduct({ imageUrl: "shoe.jpg" }, topItem), null);
  assert.equal(toAvailablePopularProduct(null, topItem), null);
});

test("initial colorway falls back to an available colorway with an image", () => {
  const result = toAvailablePopularProduct({
    stocks: [{ colorway: "BLACK", quantity: 1 }, { colorway: "WHITE", quantity: 1 }],
    colorwayImages: { WHITE: "white.jpg" }
  }, topItem);
  assert.equal(result._popularColorway, "WHITE");
  assert.equal(result._popularUsesExactColorway, false);
  assert.equal(toAvailablePopularProduct({ stocks: [{ colorway: "BLACK", quantity: 1 }] }, topItem), null);
});

test("default colorway is used when it is the only available option", () => {
  const result = toAvailablePopularProduct({
    stocks: [{ colorway: null, quantity: 1 }, { colorway: "BLACK", quantity: 0 }],
    imageUrl: "shoe.jpg"
  }, { hasColorwayKey: false });
  assert.deepEqual(result.colorways, ["DEFAULT"]);
  assert.equal(result._popularColorway, "DEFAULT");
});
