import type { FastifyInstance } from "fastify";
import { mobileAccessErrorPayload } from "../../contract/access/error.js";
import { mobileVendorRuntimePayload } from "../../contract/vendor/runtime.js";
import { VendoringApiClient, type VendoringApiErrorPayload } from "../../client/vendoring/vendoringApiClient.js";

const vendoringApiClient = new VendoringApiClient();

function forwardedHeaders(request: { headers: Record<string, unknown> }): Record<string, string> {
  const headers: Record<string, string> = {};
  const cookie = request.headers.cookie;
  const authorization = request.headers.authorization;

  if ("string" === typeof cookie && "" !== cookie.trim()) {
    headers.cookie = cookie.trim();
  }

  if ("string" === typeof authorization && "" !== authorization.trim()) {
    headers.authorization = authorization.trim();
  }

  for (const key of ["x-application-key", "x-application-environment"]) {
    const value = request.headers[key];
    if (typeof value === "string" && value.trim()) headers[key] = value.trim();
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

function numberValue(value: unknown): number | null {
  if ("number" === typeof value && Number.isFinite(value)) {
    return value;
  }

  if ("string" === typeof value && "" !== value.trim()) {
    const numeric = Number(value.trim());

    return Number.isFinite(numeric) ? numeric : null;
  }

  return null;
}

function booleanValue(value: unknown): boolean | null {
  if ("boolean" === typeof value) {
    return value;
  }

  if ("string" === typeof value) {
    if (["true", "yes", "ready", "ok", "active"].includes(value.trim().toLowerCase())) {
      return true;
    }

    if (["false", "no", "blocked", "error", "inactive"].includes(value.trim().toLowerCase())) {
      return false;
    }
  }

  return null;
}

function payloadRecord(body: unknown): Record<string, unknown> {
  if (!isRecord(body)) {
    return {};
  }

  return isRecord(body.data) ? body.data : body;
}

function nestedRecord(source: Record<string, unknown>, field: string): Record<string, unknown> {
  const value = source[field];

  return isRecord(value) ? value : {};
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

function firstString(...values: unknown[]): string | null {
  for (const value of values) {
    const normalized = stringValue(value);

    if (null !== normalized) {
      return normalized;
    }
  }

  return null;
}

function alertCount(status: Record<string, unknown>, integration: Record<string, unknown>): number {
  const explicit = numberValue(status.alertCount ?? integration.alertCount);

  if (null !== explicit) {
    return Math.max(0, Math.round(explicit));
  }

  const alerts = status.alerts ?? integration.alerts;

  return Array.isArray(alerts) ? alerts.length : 0;
}

export default async function route(app: FastifyInstance): Promise<void> {
  app.get("/vendor/runtime/:vendorId", { schema: { response: { 200: mobileVendorRuntimePayload, 400: mobileAccessErrorPayload, 404: mobileAccessErrorPayload, 422: mobileAccessErrorPayload, 500: mobileAccessErrorPayload, 503: mobileAccessErrorPayload, "4xx": mobileAccessErrorPayload, "5xx": mobileAccessErrorPayload } } }, async (request, reply) => {
    const params = request.params as { vendorId?: string };
    const vendorId = stringValue(params.vendorId);

    if (null === vendorId) {
      return reply.code(400).send({ code: "invalid_vendor_id", message: "Vendor runtime request requires a vendor id." });
    }

    const headers = forwardedHeaders(request as { headers: Record<string, unknown> });
    const [financeResult, statusResult, integrationResult] = await Promise.all([
      vendoringApiClient.getRuntimeFinance(vendorId, headers),
      vendoringApiClient.getRuntimeStatus(vendorId, headers),
      vendoringApiClient.getRuntimeIntegration(vendorId, headers),
    ]);

    for (const result of [financeResult, statusResult, integrationResult]) {
      if (result.status < 200 || result.status >= 300) {
        return reply.code(result.status).send(normalizeErrorPayload(result.body));
      }
    }

    const finance = payloadRecord(financeResult.body);
    const status = payloadRecord(statusResult.body);
    const integration = payloadRecord(integrationResult.body);
    const readiness = nestedRecord(status, "readiness");
    const operations = nestedRecord(status, "operations");
    const ready = booleanValue(status.readyForOperations ?? readiness.ready ?? operations.ready) ?? false;

    return reply.code(200).send({
      vendorId,
      financeStatus: firstString(finance.status, finance.financeStatus, finance.payoutStatus),
      operationalStatus: firstString(status.status, status.operationalStatus, operations.status),
      integrationStatus: firstString(integration.status, integration.integrationStatus, integration.connectionStatus),
      alertCount: alertCount(status, integration),
      readyForOperations: ready,
      finance,
      status,
      integration,
      payload: { finance, status, integration },
    });
  });
}
