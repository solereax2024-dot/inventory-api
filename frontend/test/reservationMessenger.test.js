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

const { default: ReserveConfirmModal } = await server.ssrLoadModule("/src/components/modals/customer/ReserveConfirmModal.jsx");
const { default: ReserveSuccessModal } = await server.ssrLoadModule("/src/components/modals/customer/ReserveSuccessModal.jsx");

const props = {
  isOpen: true,
  messengerUrl: "https://m.me/solereax",
  messengerDetails: "Item: Shoe\nSize: US 8",
  product: { name: "Shoe" },
  reserve: { colorway: "BLACK", size: "8", quantity: 1, customerName: "Customer", customerContact: "123", mop: "GCASH", notes: "" },
  CUSTOMER_MOP_OPTIONS: [{ value: "GCASH", label: "GCash" }],
  selectedSizePrice: null,
  estimatedReservationValue: null,
  promoAppliedTotal: null
};

test("one confirmation dialog offers Messenger and explains the unsaved state", () => {
  const html = renderToStaticMarkup(React.createElement(ReserveConfirmModal, props));
  assert.equal((html.match(/role="dialog"/g) || []).length, 1);
  assert.match(html, /Review reservation/);
  assert.match(html, /not saved yet/i);
  assert.match(html, /paste and send/i);
  assert.match(html, /return here to submit/i);
  assert.match(html, /<details class="reserve-messenger-details">/);
  assert.match(html, /View \/ copy message/);
  assert.match(html, /Item: Shoe/);
  assert.match(html, /target="_blank"/);
  assert.match(html, /Send to Messenger/);
  assert.doesNotMatch(html, /submit reservation<\/button>/i);
  assert.doesNotMatch(html, /super admin|No notes provided/);
  assert.match(html, /Payment method/);
});

test("confirmation is enabled only after Messenger opens and while not submitting", () => {
  const opened = renderToStaticMarkup(React.createElement(ReserveConfirmModal, { ...props, hasOpenedMessenger: true }));
  assert.match(opened, /I sent it — submit reservation/);
  assert.match(opened, /not saved yet/i);
  assert.match(opened, /Open Messenger again/);
  assert.match(opened, /aria-label="Promo code"[^>]*disabled=""/);
  const submitting = renderToStaticMarkup(React.createElement(ReserveConfirmModal, { ...props, hasOpenedMessenger: true, isSubmitting: true }));
  assert.match(submitting, /disabled=""[^>]*>Submitting/);
});

test("copy errors remain visible with access to the manual fallback", () => {
  const html = renderToStaticMarkup(React.createElement(ReserveConfirmModal, {
    ...props, hasOpenedMessenger: true, messengerMessage: "Could not copy automatically. Open View / copy message to copy manually."
  }));
  assert.match(html, /Could not copy automatically/);
  assert.match(html, /aria-label="Reservation details to send"/);
  assert.match(html, /Copy details/);
});

test("Messenger cannot be opened while the promo code is being checked", () => {
  const html = renderToStaticMarkup(React.createElement(ReserveConfirmModal, { ...props, isApplyingPromo: true }));
  assert.match(html, /aria-disabled="true">Send to Messenger/);
});

test("successful submission offers a return to the catalog", () => {
  const html = renderToStaticMarkup(React.createElement(ReserveSuccessModal, { isOpen: true }));
  assert.match(html, /reservation has been submitted/i);
  assert.match(html, /Back to collections/);
});
