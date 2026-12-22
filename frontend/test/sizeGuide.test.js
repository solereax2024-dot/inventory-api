import test from "node:test";
import assert from "node:assert/strict";
import { getBrandSizeGuide, getGuideSectionForContext, getGuideSizeValues } from "../src/utils/sizeGuide.js";

test("Adidas size charts omit unavailable placeholder sizes from selection", () => {
  const guide = getBrandSizeGuide("Adidas");
  const men = getGuideSectionForContext(guide, { sizeGroup: "MEN", department: "UNISEX" });
  const women = getGuideSectionForContext(guide, { sizeGroup: "WOMEN", department: "UNISEX" });

  assert.deepEqual(getGuideSizeValues(men, "MEN").slice(-4), ["17", "18", "19", "20"]);
  assert.deepEqual(getGuideSizeValues(women, "WOMEN").slice(-4), ["14", "14.5", "15", "15.5"]);
  assert.ok(!getGuideSizeValues(men, "MEN").some((size) => /^-+$/.test(size)));
});
