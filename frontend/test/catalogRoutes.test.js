import test from "node:test";
import assert from "node:assert/strict";
import { getLandingPath, getLegacySalePath } from "../src/utils/catalogRoutes.js";

test("landing goes to sale only when a sale is active", () => {
  assert.equal(getLandingPath(true), "/sale");
  assert.equal(getLandingPath(false), "/collections");
});

test("landing retains other query parameters and removes the old sale flag", () => {
  assert.equal(getLandingPath(true, "?sale=false&brand=Nike&q=Air+Max", "#products"), "/sale?brand=Nike&q=Air+Max#products");
  assert.equal(getLandingPath(false, "?sale=true&brand=Nike", "#products"), "/collections?brand=Nike#products");
});

test("legacy sale links redirect without losing other filters", () => {
  assert.equal(getLegacySalePath("?brand=Nike&sale=TRUE&q=Air+Max", "#products"), "/sale?brand=Nike&q=Air+Max#products");
  assert.equal(getLegacySalePath("?sale=true&sale=false"), "/sale");
});

test("regular collection links are not redirected", () => {
  assert.equal(getLegacySalePath("?brand=Nike"), null);
  assert.equal(getLegacySalePath("?sale=false"), null);
});
