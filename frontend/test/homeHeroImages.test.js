import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { getHomeHeroImages } from "../src/utils/homeHeroImages.js";

test("desktop and mobile use independently ordered galleries", () => {
  const settings = { heroImageUrls: ["desktop-1", "desktop-2"], mobileHeroImageUrls: ["mobile-1", "mobile-2", "mobile-3"] };
  assert.deepEqual(getHomeHeroImages(settings, false), ["desktop-1", "desktop-2"]);
  assert.deepEqual(getHomeHeroImages(settings, true), ["mobile-1", "mobile-2", "mobile-3"]);
});

test("mobile falls back to desktop and legacy images when no mobile images exist", () => {
  assert.deepEqual(getHomeHeroImages({ heroImageUrls: ["desktop"], mobileHeroImageUrls: [] }, true), ["desktop"]);
  assert.deepEqual(getHomeHeroImages({ heroImageUrl: "legacy" }, true), ["legacy"]);
  assert.deepEqual(getHomeHeroImages({ mobileHeroImageUrls: ["mobile"] }, false), []);
  assert.deepEqual(getHomeHeroImages({}, true), []);
});

test("banner auto-rotates multiple images without visible navigation controls", () => {
  const homepage = readFileSync(new URL("../src/pages/customer/HomePage.jsx", import.meta.url), "utf8");
  assert.match(homepage, /heroImages\.length < 2 \|\| reducedMotion/);
  assert.match(homepage, /window\.setInterval\(\(\) => setHeroIndex/);
  assert.doesNotMatch(homepage, /home-hero-controls|Previous banner|Next banner|Pause banner rotation|Play banner rotation/);
});
