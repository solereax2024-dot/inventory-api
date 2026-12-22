import test, { after } from "node:test";
import assert from "node:assert/strict";
import React from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { createServer } from "vite";
import { fileURLToPath } from "node:url";

const server = await createServer({
  root: fileURLToPath(new URL("..", import.meta.url)),
  server: { middlewareMode: true, hmr: false },
  appType: "custom",
  logLevel: "silent"
});
after(() => server.close());

const { default: ReserveSizeGrid } = await server.ssrLoadModule("/src/components/catalog/ReserveSizeGrid.jsx");
const { default: ReserveConfirmModal } = await server.ssrLoadModule("/src/components/modals/customer/ReserveConfirmModal.jsx");
const { buildSizeStateRows } = await server.ssrLoadModule("/src/utils/stock.js");

test("pre-order sizes are selectable and show their selected state", () => {
  const section = { key: "MEN", label: "Men's US", rows: [
    { baseSize: "8", displaySize: "8", total: 0 },
    { baseSize: "9", displaySize: "9", total: 2, soldRecently: 1 }
  ] };
  let selected;
  const props = { section, selectedSize: "8", activeSizeGroup: "MEN", onSelect: (...args) => { selected = args; } };
  const grid = ReserveSizeGrid(props);
  const buttons = grid.props.children[1].props.children;
  assert.equal(buttons[0].props.disabled, undefined);
  assert.equal(buttons[0].props["aria-pressed"], true);
  assert.doesNotMatch(buttons[0].props.className, /unavailable/);
  buttons[0].props.onClick();
  assert.deepEqual(selected, ["8", "MEN"]);
  const html = renderToStaticMarkup(React.createElement(ReserveSizeGrid, props));
  assert.match(html, /Pre-order/);
  assert.match(html, /2 available - 1 sold recently/);
  assert.doesNotMatch(html, /Out of stock|disabled/);
});

test("a missing pre-order stock price remains unknown instead of becoming zero", () => {
  const product = { stocks: [
    { colorway: "BLACK", size: "8", sizeGroup: "STANDARD", quantity: 0, price: null },
    { colorway: "BLACK", size: "9", sizeGroup: "STANDARD", quantity: 0, price: 0 }
  ] };
  const rows = buildSizeStateRows(product, "BLACK", "MEN", "MEN", ["8", "9", "10"]);
  assert.deepEqual(rows.map((row) => row.price), [null, 0, null]);
});

test("confirmation does not show a zero total for an unknown price", () => {
  const html = renderToStaticMarkup(React.createElement(ReserveConfirmModal, {
    isOpen: true,
    product: { name: "Shoe" },
    reserve: { colorway: "BLACK", size: "8", quantity: 1, customerName: "Customer", customerContact: "123", mop: "GCASH", notes: "" },
    isSelectedSizePreOrder: true,
    selectedSizePrice: null,
    CUSTOMER_MOP_OPTIONS: [],
    estimatedReservationValue: null,
    promoAppliedTotal: null
  }));
  assert.match(html, /Pre-Order Item/);
  assert.equal((html.match(/To be confirmed/g) || []).length, 2);
  assert.doesNotMatch(html, /₱0\.00/);
});
