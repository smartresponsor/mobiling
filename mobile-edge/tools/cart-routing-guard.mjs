import assert from "node:assert/strict";
import { createServer } from "node:http";
import { once } from "node:events";
import Fastify from "fastify";

const calls = [];
const upstream = createServer((request, response) => {
  calls.push([request.method, request.url, request.headers["x-cart-token"]]);
  response.setHeader("x-cart-token", "rotated");
  response.setHeader("content-type", "application/json");
  response.end(JSON.stringify({ cartToken: "rotated", items: [] }));
});
const app = Fastify();
try {
  upstream.listen(0, "127.0.0.1");
  await once(upstream, "listening");
  process.env.CARTING_API_BASE_URL = "http://127.0.0.1:" + upstream.address().port;
  const { default: cart } = await import("../dist/routes/cart/mobile.js");
  await app.register(cart);
  for (const [method, url, payload, verb, path] of [
    ["GET", "/cart/current", undefined, "GET", "/api/cart/current"],
    ["POST", "/cart/item", { offerReference: "demo", quantity: 1 }, "POST", "/api/cart/item"],
    ["POST", "/cart/item/quantity/7", { quantity: 2 }, "PATCH", "/api/cart/item/7"],
    ["POST", "/cart/item/omit/7", undefined, "DELETE", "/api/cart/item/7"],
    ["POST", "/cart/checkout-handoff", undefined, "POST", "/api/cart/checkout/handoff"],
  ]) {
    const result = await app.inject({ method, url, payload, headers: { "x-cart-token": "original" } });
    assert.equal(result.statusCode, 200, url + " " + result.body);
    assert.equal(result.headers["x-cart-token"], "rotated");
    assert.deepEqual(calls.shift(), [verb, path, "original"]);
  }
  assert.equal(calls.length, 0);
  console.log("All five cart routes preserve cart identity and match Symfony App.");
} finally {
  await app.close();
  upstream.close();
}
