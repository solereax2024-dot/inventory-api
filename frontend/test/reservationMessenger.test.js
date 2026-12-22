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

const { default: ReserveMessengerModal } = await server.ssrLoadModule("/src/components/modals/customer/ReserveMessengerModal.jsx");
const { default: ReserveSuccessModal } = await server.ssrLoadModule("/src/components/modals/customer/ReserveSuccessModal.jsx");

const props = {
  isOpen: true,
  messengerUrl: "https://m.me/solereax",
  details: "Item: Shoe\nSize: US 8"
};

test("Messenger step explains that the reservation is not yet saved", () => {
  const html = renderToStaticMarkup(React.createElement(ReserveMessengerModal, props));
  assert.match(html, /reservation is not saved yet/i);
  assert.match(html, /paste and send/i);
  assert.match(html, /cannot automatically verify/i);
  assert.match(html, /Item: Shoe/);
  assert.match(html, /target="_blank"/);
  assert.match(html, /disabled=""[^>]*>I have sent the message/);
});

test("confirmation is enabled only after Messenger opens and while not submitting", () => {
  const opened = renderToStaticMarkup(React.createElement(ReserveMessengerModal, { ...props, hasOpenedMessenger: true }));
  assert.match(opened, /<button type="button" class="btn-primary reserve-success-primary-btn">I have sent/);
  const submitting = renderToStaticMarkup(React.createElement(ReserveMessengerModal, { ...props, hasOpenedMessenger: true, isSubmitting: true }));
  assert.match(submitting, /disabled=""[^>]*>Submitting/);
});

test("successful submission offers a return to the catalog", () => {
  const html = renderToStaticMarkup(React.createElement(ReserveSuccessModal, { isOpen: true }));
  assert.match(html, /reservation has been submitted/i);
  assert.match(html, /Back to collections/);
});
