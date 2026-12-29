import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { isPaddleProductType } from "../src/utils/productType.js";

test("recognizes paddle types independently of brand and formatting", () => {
  for (const type of ["PICKLEBALL_PADDLE", "pickleball paddle", " Paddle ", "pickleball-paddles"]) {
    assert.equal(isPaddleProductType(type), true, type);
  }
});

test("does not apply paddle styling to other products", () => {
  for (const type of [undefined, "", "PICKLEBALL_SHOES", "PADDLE_BAG", "SPORTS"]) {
    assert.equal(isPaddleProductType(type), false, String(type));
  }
});

test("paddle sizing is scoped to the mobile collections grid", () => {
  const css = readFileSync(new URL("../src/styles/product-card.css", import.meta.url), "utf8");
  const mobile = css.slice(css.indexOf("@media (max-width: 720px)"), css.indexOf("@media (max-width: 420px)"));
  assert.match(mobile, /\.catalog-product-grid \.product-card--paddle \.product-image-wrap\s*\{[^}]*height:\s*auto;[^}]*aspect-ratio:\s*1\s*\/\s*1;/s);
  assert.match(mobile, /\.catalog-product-grid \.product-card--paddle \.product-image\s*\{[^}]*object-fit:\s*contain;/s);
  assert.match(mobile, /\.catalog-product-grid \.product-card--paddle \.product-card-footer\s*\{[^}]*margin-top:\s*0;/s);
});
