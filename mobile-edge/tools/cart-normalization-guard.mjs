import assert from "node:assert/strict";
import { normalizeCart, normalizeCheckoutHandoff } from "../dist/routes/cart/normalizer.js";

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

console.log("Cart normalization guard passed: surface, mutation, handoff, and fallback payloads.");
