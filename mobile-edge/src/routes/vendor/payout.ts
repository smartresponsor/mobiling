import type { FastifyInstance } from "fastify";
import { mobileAccessErrorPayload } from "../../contract/access/error.js";
import { mobileVendorPayoutPayload, mobileVendorPayoutRequestHandoffPayload, mobileVendorPayoutRequestHandoffRequest } from "../../contract/vendor/payout.js";
import { VendoringApiClient, type VendoringApiErrorPayload } from "../../client/vendoring/vendoringApiClient.js";

const vendoringApiClient = new VendoringApiClient();

function forwardedHeaders(request: { headers: Record<string, unknown> }): Record<string, string> {
  const headers: Record<string, string> = {};
  const cookie = request.headers.cookie;
  const authorization = request.headers.authorization;
  const applicationKey = request.headers["x-application-key"];
  const applicationEnvironment = request.headers["x-application-environment"];

  if ("string" === typeof cookie && "" !== cookie.trim()) {
    headers.cookie = cookie.trim();
  }

  if ("string" === typeof authorization && "" !== authorization.trim()) {
    headers.authorization = authorization.trim();
  }
  if ("string" === typeof applicationKey && "" !== applicationKey.trim()) {
    headers["x-application-key"] = applicationKey.trim();
  }
  if ("string" === typeof applicationEnvironment && "" !== applicationEnvironment.trim()) {
    headers["x-application-environment"] = applicationEnvironment.trim();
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

function numberValue(value: unknown): number {
  if ("number" === typeof value && Number.isFinite(value)) {
    return value;
  }

  if ("string" === typeof value && "" !== value.trim()) {
    const numeric = Number(value.trim());

    return Number.isFinite(numeric) ? numeric : 0;
  }

  return 0;
}

function nullablePayloadString(source: Record<string, unknown>, field: string): string | null | undefined {
  if (!Object.prototype.hasOwnProperty.call(source, field)) {
    return undefined;
  }

  const value = source[field];

  if (null === value) {
    return null;
  }

  return stringValue(value);
}

function nullablePayloadNumber(source: Record<string, unknown>, field: string): number | null | undefined {
  if (!Object.prototype.hasOwnProperty.call(source, field)) {
    return undefined;
  }

  if (null === source[field]) {
    return null;
  }

  return numberValue(source[field]);
}

function normalizePayoutRequest(body: unknown): Record<string, unknown> | null {
  if (!isRecord(body)) {
    return null;
  }

  const payload: Record<string, unknown> = {};
  const requestedAmount = nullablePayloadNumber(body, "requestedAmount");
  const currency = nullablePayloadString(body, "currency");
  const note = nullablePayloadString(body, "note");

  if (undefined !== requestedAmount) {
    payload.requestedAmount = requestedAmount;
  }
  if (undefined !== currency) {
    payload.currency = currency;
  }
  if (undefined !== note) {
    payload.note = note;
  }

  return payload;
}

function normalizeErrorPayload(body: unknown): VendoringApiErrorPayload {
  if (isRecord(body) && "string" === typeof body.code && "string" === typeof body.message) {
    return { code: body.code, message: body.message };
  }

  if (isRecord(body) && "string" === typeof body.error) {
    return { code: body.error, message: body.error.replace(/_/g, " ") };
  }

  return { code: "vendoring_api_error", message: "Vendoring API returned an unexpected response." };
}

function payoutPayload(body: unknown): Record<string, unknown> {
  if (!isRecord(body)) {
    return {};
  }

  return isRecord(body.data) ? body.data : body;
}

export default async function route(app: FastifyInstance): Promise<void> {
  app.get("/vendor/payout/:vendorId", { schema: { response: { 200: mobileVendorPayoutPayload, 400: mobileAccessErrorPayload, 404: mobileAccessErrorPayload, 422: mobileAccessErrorPayload, 500: mobileAccessErrorPayload, 503: mobileAccessErrorPayload, "4xx": mobileAccessErrorPayload, "5xx": mobileAccessErrorPayload } } }, async (request, reply) => {
    const params = request.params as { vendorId?: string };
    const vendorId = stringValue(params.vendorId);

    if (null === vendorId) {
      return reply.code(400).send({ code: "invalid_vendor_id", message: "Vendor payout request requires a vendor id." });
    }

    const result = await vendoringApiClient.getPayout(vendorId, forwardedHeaders(request as { headers: Record<string, unknown> }));

    if (result.status < 200 || result.status >= 300) {
      return reply.code(result.status).send(normalizeErrorPayload(result.body));
    }

    const root = payoutPayload(result.body);

    return reply.code(200).send({
      vendorId: stringValue(root.vendorId) ?? vendorId,
      payoutStatus: stringValue(root.payoutStatus ?? root.status),
      currency: stringValue(root.currency),
      availableAmount: numberValue(root.availableAmount),
      pendingAmount: numberValue(root.pendingAmount),
      payoutAccountLabel: stringValue(root.payoutAccountLabel ?? root.accountLabel),
      payload: root,
    });
  });

  app.post("/vendor/payout/:vendorId/request-handoff", { schema: { body: mobileVendorPayoutRequestHandoffRequest, response: { 200: mobileVendorPayoutRequestHandoffPayload, 202: mobileVendorPayoutRequestHandoffPayload, 400: mobileAccessErrorPayload, 404: mobileAccessErrorPayload, 422: mobileAccessErrorPayload, 500: mobileAccessErrorPayload, 503: mobileAccessErrorPayload, "4xx": mobileAccessErrorPayload, "5xx": mobileAccessErrorPayload } } }, async (request, reply) => {
    const params = request.params as { vendorId?: string };
    const vendorId = stringValue(params.vendorId);

    if (null === vendorId) {
      return reply.code(400).send({ code: "invalid_vendor_id", message: "Vendor payout handoff requires a vendor id." });
    }

    const handoffRequest = normalizePayoutRequest(request.body);

    if (null === handoffRequest) {
      return reply.code(422).send({ code: "invalid_payout_request_handoff", message: "Vendor payout handoff requires a JSON object." });
    }

    const result = await vendoringApiClient.requestPayoutHandoff(vendorId, handoffRequest, forwardedHeaders(request as { headers: Record<string, unknown> }));

    if (result.status < 200 || result.status >= 300) {
      return reply.code(result.status).send(normalizeErrorPayload(result.body));
    }

    const root = payoutPayload(result.body);

    return reply.code(result.status === 202 ? 202 : 200).send({
      vendorId: stringValue(root.vendorId) ?? vendorId,
      status: stringValue(root.status) ?? "requested",
      handoffOwner: "Paying",
      handoffMode: stringValue(root.handoffMode) ?? "paying_payout_request",
      nextAction: stringValue(root.nextAction) ?? "Continue in the Paying payout flow.",
      payoutRequestId: stringValue(root.payoutRequestId ?? root.requestId),
      payload: root,
    });
  });
}
