import type { FastifyInstance } from "fastify";
import { CartingApiClient, type CartingApiErrorPayload } from "../../client/carting/cartingApiClient.js";
import { mobileAccessErrorPayload } from "../../contract/access/error.js";
import {
  mobileCartCheckoutHandoffPayload,
  mobileCartItemMutationRequest,
  mobileCartItemQuantityRequest,
  mobileCartPayload,
} from "../../contract/cart/index.js";
import { normalizeCart, normalizeCheckoutHandoff } from "./normalizer.js";

const cartingApiClient = new CartingApiClient();

function forwardedHeaders(request: { headers: Record<string, unknown> }): Record<string, string> {
  const headers: Record<string, string> = {};
  const cookie = request.headers.cookie;
  const authorization = request.headers.authorization;
  const cartToken = request.headers["x-cart-token"];

  if ("string" === typeof cookie && "" !== cookie.trim()) {
    headers.cookie = cookie.trim();
  }

  if ("string" === typeof authorization && "" !== authorization.trim()) {
    headers.authorization = authorization.trim();
  }

  if ("string" === typeof cartToken && "" !== cartToken.trim()) {
    headers["x-cart-token"] = cartToken.trim();
  }

  return headers;
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return null !== value && "object" === typeof value && !Array.isArray(value);
}

function stringValue(value: unknown): string | null {
  if ("string" === typeof value && "" !== value.trim()) {
    return value.trim();
  }

  if ("number" === typeof value && Number.isFinite(value)) {
    return String(value);
  }

  return null;
}

function normalizeErrorPayload(body: unknown): CartingApiErrorPayload {
  if (isRecord(body) && "string" === typeof body.code && "string" === typeof body.message) {
    return { code: body.code, message: body.message };
  }

  if (isRecord(body) && "string" === typeof body.error) {
    return { code: body.error, message: body.error.replace(/_/g, " ") };
  }

  return { code: "carting_api_error", message: "Carting API returned an unexpected response." };
}

export default async function route(app: FastifyInstance): Promise<void> {
  app.get("/cart/current", { schema: { response: { 200: mobileCartPayload, 400: mobileAccessErrorPayload, 404: mobileAccessErrorPayload, 422: mobileAccessErrorPayload, 500: mobileAccessErrorPayload, 503: mobileAccessErrorPayload } } }, async (request, reply) => {
    const result = await cartingApiClient.getCurrentCart(forwardedHeaders(request as { headers: Record<string, unknown> }));

    if (result.status < 200 || result.status >= 300) {
      return reply.code(result.status).send(normalizeErrorPayload(result.body));
    }

    return reply.code(200).send(normalizeCart(result.body));
  });

  app.post("/cart/item", { schema: { body: mobileCartItemMutationRequest, response: { 200: mobileCartPayload, 201: mobileCartPayload, 400: mobileAccessErrorPayload, 404: mobileAccessErrorPayload, 422: mobileAccessErrorPayload, 500: mobileAccessErrorPayload, 503: mobileAccessErrorPayload } } }, async (request, reply) => {
    const result = await cartingApiClient.addItem(request.body, forwardedHeaders(request as { headers: Record<string, unknown> }));

    if (result.status < 200 || result.status >= 300) {
      return reply.code(result.status).send(normalizeErrorPayload(result.body));
    }

    return reply.code(201 === result.status ? 201 : 200).send(normalizeCart(result.body));
  });

  app.post("/cart/item/quantity/:itemId", { schema: { body: mobileCartItemQuantityRequest, response: { 200: mobileCartPayload, 400: mobileAccessErrorPayload, 404: mobileAccessErrorPayload, 409: mobileAccessErrorPayload, 422: mobileAccessErrorPayload, 500: mobileAccessErrorPayload, 503: mobileAccessErrorPayload } } }, async (request, reply) => {
    const params = request.params as { itemId: string };
    const result = await cartingApiClient.updateItem(params.itemId, request.body, forwardedHeaders(request as { headers: Record<string, unknown> }));

    if (result.status < 200 || result.status >= 300) {
      return reply.code(result.status).send(normalizeErrorPayload(result.body));
    }

    return reply.code(200).send(normalizeCart(result.body));
  });

  app.post("/cart/item/omit/:itemId", { schema: { response: { 200: mobileCartPayload, 400: mobileAccessErrorPayload, 404: mobileAccessErrorPayload, 409: mobileAccessErrorPayload, 422: mobileAccessErrorPayload, 500: mobileAccessErrorPayload, 503: mobileAccessErrorPayload } } }, async (request, reply) => {
    const params = request.params as { itemId: string };
    const result = await cartingApiClient.removeItem(params.itemId, forwardedHeaders(request as { headers: Record<string, unknown> }));

    if (result.status < 200 || result.status >= 300) {
      return reply.code(result.status).send(normalizeErrorPayload(result.body));
    }

    return reply.code(200).send(normalizeCart(result.body));
  });

  app.post("/cart/checkout-handoff", { schema: { response: { 200: mobileCartCheckoutHandoffPayload, 201: mobileCartCheckoutHandoffPayload, 400: mobileAccessErrorPayload, 404: mobileAccessErrorPayload, 409: mobileAccessErrorPayload, 422: mobileAccessErrorPayload, 500: mobileAccessErrorPayload, 503: mobileAccessErrorPayload } } }, async (request, reply) => {
    const result = await cartingApiClient.prepareCheckoutHandoff(forwardedHeaders(request as { headers: Record<string, unknown> }));

    if (result.status < 200 || result.status >= 300) {
      return reply.code(result.status).send(normalizeErrorPayload(result.body));
    }

    const cartToken = stringValue((request as { headers: Record<string, unknown> }).headers["x-cart-token"]);
    return reply.code(201 === result.status ? 201 : 200).send(normalizeCheckoutHandoff(result.body, cartToken));
  });
}
