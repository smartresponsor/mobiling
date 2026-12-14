import assert from "node:assert/strict";
import { createServer } from "node:http";
import { once } from "node:events";
import Fastify from "fastify";

const calls = [];
const server = createServer(async (req, res) => {
  let body = "";
  for await (const chunk of req) body += chunk;
  calls.push([req.url, req.headers.cookie, JSON.parse(body || "{}")]);
  res.writeHead(202, { "content-type": "application/json" });
  res.end(JSON.stringify({ status: "verification_pending", requiresVerification: true }));
});
const app = Fastify();
try {
  server.listen(0, "127.0.0.1");
  await once(server, "listening");
  process.env.ACCESSING_API_BASE_URL = "http://127.0.0.1:" + server.address().port;
  const { default: access } = await import("../dist/routes/access/mobile.js");
  await app.register(access);
  for (const action of ["verification/resend", "verification/confirm", "second-factor/challenge", "second-factor/verify"]) {
    const url = "/access/" + action;
    const code = /confirm|verify/.test(action) ? { code: "123456" } : {};
    const cookie = "session=fixture";
    const legacy = await app.inject({ method: "POST", url, headers: { cookie }, payload: code.code ? code : undefined });
    assert.equal(legacy.statusCode, 202, legacy.body);
    assert.deepEqual(calls.shift(), ["/api" + url, cookie, code]);
    const payload = { ...code, pendingToken: "a".repeat(48) };
    const mobile = await app.inject({ method: "POST", url, payload });
    assert.equal(mobile.statusCode, 202, mobile.body);
    assert.deepEqual(calls.shift(), ["/api" + url, undefined, payload]);
    const invalid = await app.inject({ method: "POST", url, payload: { ...code, pendingToken: "short" } });
    assert.equal(invalid.statusCode, 400);
    assert.equal(calls.length, 0);
  }
  console.log("Access continuation passed for four routes with cookie, pending token and invalid input.");
} finally {
  await app.close();
  server.close();
}
