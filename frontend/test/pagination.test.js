import test from "node:test";
import assert from "node:assert/strict";
import { getPaginationItems } from "../src/utils/pagination.js";

const values = (page, total) => getPaginationItems(page, total).map((item) => item.value);

test("shows all page numbers for small ranges", () => {
  assert.deepEqual(values(1, 1), [1]);
  assert.deepEqual(values(3, 5), [1, 2, 3, 4, 5]);
});

test("uses the Collections page window and ellipses for larger ranges", () => {
  assert.deepEqual(values(1, 10), [1, 2, 3, 4, "right", 10]);
  assert.deepEqual(values(5, 10), [1, "left", 4, 5, 6, "right", 10]);
  assert.deepEqual(values(10, 10), [1, "left", 7, 8, 9, 10]);
});
