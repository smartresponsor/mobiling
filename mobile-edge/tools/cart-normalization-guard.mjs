import assert from "node:assert/strict";
import { normalizeCart, normalizeCartError, normalizeCheckoutHandoff } from "../dist/routes/cart/normalizer.js";

const summary = {
  cartToken: "cart-token-1",
  currencyCode: "USD",
  itemCount: 2,
  subtotalMinor: 2500,
  totalMinor: 2500,
  items: [
    {
      id: 17,
      offerReference: "offer-1",
      title: "Authoritative title",
      quantity: 2,
      unitPriceMinor: 1250,
      lineTotalMinor: 2500,
    },
  ],
};

const surface = normalizeCart({
  word: "cart",
  cartToken: "cart-token-1",
  slots: { summary },
});

assert.equal(surface.cartToken, "cart-token-1");
assert.equal(surface.currencyCode, "USD");
assert.equal(surface.itemCount, 2);
assert.equal(surface.totalMinor, 2500);
assert.deepEqual(surface.items, [
  {
    itemId: "17",
    offerReference: "offer-1",
    title: "Authoritative title",
    unitPriceMinor: 1250,
    currencyCode: "USD",
    quantity: 2,
    lineTotalMinor: 2500,
    metadata: {},
  },
]);

const mutation = normalizeCart({ changed: true, message: "Updated", summary });
assert.equal(mutation.cartToken, "cart-token-1");
assert.equal(mutation.subtotalMinor, 2500);

const handoff = normalizeCheckoutHandoff(
  { handoffReference: "handoff-1" },
  "cart-token-1",
);

assert.equal(handoff.handoffId, "handoff-1");
assert.equal(handoff.cartToken, "cart-token-1");
assert.equal(handoff.status, "prepared");

const unavailable = normalizeCart(null);
assert.equal(unavailable.cartToken, "cart-unavailable");
assert.deepEqual(unavailable.items, []);

assert.deepEqual(
  normalizeCartError({ code: "cart_conflict", message: "Cart changed.", fieldErrors: { quantity: ["Reload required.", ""] } }),
  { code: "cart_conflict", message: "Cart changed.", fieldErrors: { quantity: ["Reload required."] } },
);
assert.deepEqual(
  normalizeCartError({ code: "cart_validation_failed", message: "Quantity is invalid.", fieldErrors: { quantity: ["Must be at least 1."] } }),
  { code: "cart_validation_failed", message: "Quantity is invalid.", fieldErrors: { quantity: ["Must be at least 1."] } },
);
assert.deepEqual(
  normalizeCartError({ error: "carting_api_unavailable" }),
  { code: "carting_api_unavailable", message: "carting api unavailable" },
);
assert.deepEqual(
  normalizeCartError("malformed"),
  { code: "carting_api_error", message: "Carting API returned an unexpected response." },
);

console.log("Cart normalization guard passed: surface, mutation, handoff, errors, and fallback payloads.");
