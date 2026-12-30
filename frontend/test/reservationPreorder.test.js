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
const { default: ProductCard } = await server.ssrLoadModule("/src/components/catalog/ProductCard.jsx");
const { buildSizeStateRows } = await server.ssrLoadModule("/src/utils/stock.js");

test("all sizes are selectable and the grid displays only size numbers", () => {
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
  buttons[1].props.onClick();
  assert.deepEqual(selected, ["9", "MEN"]);
  const html = renderToStaticMarkup(React.createElement(ReserveSizeGrid, props));
  assert.doesNotMatch(html, /Pre-order|available|sold recently|Out of stock|disabled/i);
  assert.match(html, /aria-label="US 8"/);
  assert.match(html, /aria-label="US 9"/);
});

test("final reservation review shows available-size confirmation", () => {
  const html = renderToStaticMarkup(React.createElement(ReserveConfirmModal, {
    isOpen: true,
    product: { name: "Shoe" },
    reserve: { colorway: "BLACK", size: "8", quantity: 1, customerName: "Customer", customerContact: "123", mop: "GCASH", notes: "" },
    isSelectedSizePreOrder: false,
    selectedSizePrice: 2500,
    selectedSizeLabel: "US 8",
    CUSTOMER_MOP_OPTIONS: [],
    estimatedReservationValue: 2500,
    promoAppliedTotal: 2500
  }));
  assert.match(html, /Great news! This size is available and ready to reserve\./);
  assert.match(html, /aria-label="Item details"/);
  assert.doesNotMatch(html, /ReserveSizeAvailabilityModal|Choose another size/);
});

test("final reservation review explains pre-order availability and estimated arrival", () => {
  const html = renderToStaticMarkup(React.createElement(ReserveConfirmModal, {
    isOpen: true,
    product: { name: "Shoe" },
    reserve: { colorway: "BLACK", size: "8", quantity: 1, customerName: "Customer", customerContact: "123", mop: "GCASH", notes: "" },
    isSelectedSizePreOrder: true,
    selectedSizePrice: null,
    selectedSizeLabel: "US 8",
    CUSTOMER_MOP_OPTIONS: [],
    estimatedReservationValue: null,
    promoAppliedTotal: null
  }));
  assert.match(html, /This size is currently out of stock and available for pre-order\./);
  assert.match(html, /Estimated arrival is around 2 weeks, subject to supplier availability\./);
  assert.match(html, /Pre-Order Item/);
});

test("out-of-stock catalog cards do not show a pre-order badge", () => {
  const html = renderToStaticMarkup(React.createElement(ProductCard, {
    product: {
      id: 1,
      name: "Test Shoe",
      mainColor: "BLACK",
      colorways: ["BLACK"],
      colorwayDetails: { BLACK: { hasStock: false } }
    },
    onReserveClick() {}
  }));
  assert.match(html, /Test Shoe/);
  assert.doesNotMatch(html, /product-sold-out-badge|pre-order/i);
  assert.doesNotMatch(html, />Sold Out</);
});

test("catalog cards link to the selected product and colorway", () => {
  const html = renderToStaticMarkup(React.createElement(ProductCard, {
    product: { id: 12, name: "Test Shoe", mainColor: "BLACK/WHITE", colorways: ["BLACK/WHITE"] },
    onReserveClick() {}
  }));
  assert.match(html, /<a href="\/reserve\/12\?colorway=BLACK%2FWHITE"/);
  assert.match(html, /aria-label="View Test Shoe"/);
});

test("sale cards retain separate view and sale text for responsive truncation", () => {
  const html = renderToStaticMarkup(React.createElement(ProductCard, {
    product: {
      id: 12,
      name: "Test Shoe",
      viewCount: 1234567,
      salePromotions: [{ name: "Upcoming Sale", activeNow: false, startsAt: "2999-01-01T00:00:00Z" }]
    },
    onReserveClick() {}
  }));
  assert.ok(html.includes(`<span>${(1234567).toLocaleString()}</span>`));
  assert.match(html, /class="product-sale-badge"><span>.*Soon/);
});

test("active sale pricing is visible on product cards outside the sale page", () => {
  const html = renderToStaticMarkup(React.createElement(ProductCard, {
    product: {
      id: 21,
      name: "Sale Shoe",
      price: 5000,
      salePromotions: [{ name: "Weekend Sale", discountType: "PERCENT", discountValue: 20, activeNow: true }]
    },
    showSaleBadge: false,
    onReserveClick() {}
  }));
  assert.match(html, /product-price-sale">₱4,000/);
  assert.match(html, /product-price product-price-original">₱5,000/);
  assert.doesNotMatch(html, /product-sale-badge/);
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
