import type { FastifyInstance } from "fastify";
import { PagingApiClient, type PagingApiErrorPayload } from "../../client/paging/pagingApiClient.js";
import { mobileAccessErrorPayload } from "../../contract/access/error.js";
import { mobilePageAcceptancePayload, mobilePageAcceptanceRequest, mobilePageListPayload, mobilePageViewPayload } from "../../contract/page/index.js";

const pagingApiClient = new PagingApiClient();

function forwardedHeaders(request: { headers: Record<string, unknown> }): Record<string, string> {
  const headers: Record<string, string> = {};
  const cookie = request.headers.cookie;
  const authorization = request.headers.authorization;
  if ("string" === typeof cookie && "" !== cookie.trim()) headers.cookie = cookie.trim();
  if ("string" === typeof authorization && "" !== authorization.trim()) headers.authorization = authorization.trim();
  for (const key of ["x-application-key", "x-application-environment"]) {
    const value = request.headers[key];
    if (typeof value === "string" && value.trim()) headers[key] = value.trim();
  }
  return headers;
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return null !== value && "object" === typeof value && !Array.isArray(value);
}

function recordValue(value: unknown): Record<string, unknown> {
  return isRecord(value) ? value : {};
}

function stringValue(value: unknown): string | null {
  if ("string" === typeof value && "" !== value.trim()) return value.trim();
  if ("number" === typeof value && Number.isFinite(value)) return String(value);
  return null;
}

function integerValue(value: unknown): number | null {
  if ("number" === typeof value && Number.isFinite(value)) return Math.max(0, Math.round(value));
  if ("string" === typeof value && "" !== value.trim()) {
    const numeric = Number(value.trim());
    return Number.isFinite(numeric) ? Math.max(0, Math.round(numeric)) : null;
  }
  return null;
}

function booleanValue(value: unknown, fallback = false): boolean {
  if ("boolean" === typeof value) return value;
  if ("string" === typeof value) return "true" === value.toLowerCase();
  return fallback;
}

function normalizeErrorPayload(body: unknown): PagingApiErrorPayload {
  if (isRecord(body) && "string" === typeof body.code && "string" === typeof body.message) {
    return { code: body.code, message: body.message };
  }
  return { code: "paging_api_error", message: "Paging API returned an unexpected response." };
}

function pageRoot(body: unknown): Record<string, unknown> {
  if (!isRecord(body)) return {};
  return isRecord(body.data) ? body.data : body;
}

function normalizePageSummary(value: unknown): Record<string, unknown> {
  const page = recordValue(value);
  return {
    code: stringValue(page.code ?? page.pageCode ?? page.id) ?? "page-unavailable",
    slug: stringValue(page.slug ?? page.path) ?? "unavailable",
    title: stringValue(page.title ?? page.label ?? page.name) ?? "Untitled page",
    kind: stringValue(page.kind ?? page.type),
    status: stringValue(page.status ?? page.publicationStatus),
    updatedAt: stringValue(page.updatedAt ?? page.publishedAt),
  };
}

function normalizePageList(body: unknown): Record<string, unknown> {
  const root = pageRoot(body);
  const pages = Array.isArray(root.pages) ? root.pages : Array.isArray(root.items) ? root.items : [];
  return { pages: pages.map(normalizePageSummary), payload: root };
}

function normalizePageView(body: unknown, fallbackSlug: string | null = null): Record<string, unknown> {
  const root = pageRoot(body);
  const slug = stringValue(root.slug ?? root.path) ?? fallbackSlug ?? "unavailable";
  const acceptanceRequired = booleanValue(root.acceptanceRequired ?? root.requiresAcceptance, false);
  return {
    code: stringValue(root.code ?? root.pageCode ?? root.id) ?? slug,
    slug,
    title: stringValue(root.title ?? root.label ?? root.name) ?? "Untitled page",
    kind: stringValue(root.kind ?? root.type),
    status: stringValue(root.status ?? root.publicationStatus),
    revisionNumber: integerValue(root.revisionNumber ?? root.version),
    bodyHtml: stringValue(root.bodyHtml ?? root.html ?? root.contentHtml),
    bodyText: stringValue(root.bodyText ?? root.text ?? root.contentText) ?? "",
    checksum: stringValue(root.checksum ?? root.revisionChecksum),
    renderHints: recordValue(root.renderHints),
    publishedAt: stringValue(root.publishedAt),
    updatedAt: stringValue(root.updatedAt),
    acceptanceRequired,
    accepted: booleanValue(root.accepted ?? root.isAccepted, false),
    actions: acceptanceRequired ? [{ key: "accept", label: "Accept", enabled: true, route: `page/${slug}/accept`, action: "page.accept" }] : [],
    payload: root,
  };
}

function normalizeAcceptance(body: unknown, slug: string): Record<string, unknown> {
  const root = pageRoot(body);
  return {
    status: stringValue(root.status ?? root.state) ?? "accepted",
    slug: stringValue(root.slug ?? root.pageSlug) ?? slug,
    revisionNumber: integerValue(root.revisionNumber ?? root.version),
    checksum: stringValue(root.checksum ?? root.revisionChecksum),
    accepted: booleanValue(root.accepted, true),
    acceptedAt: stringValue(root.acceptedAt),
    payload: root,
  };
}

export default async function route(app: FastifyInstance): Promise<void> {
  app.get("/page", { schema: { response: { 200: mobilePageListPayload, 503: mobileAccessErrorPayload, "4xx": mobileAccessErrorPayload, "5xx": mobileAccessErrorPayload } } }, async (request, reply) => {
    const result = await pagingApiClient.get("/page/", forwardedHeaders(request as { headers: Record<string, unknown> }));
    if (result.status < 200 || result.status >= 300) return reply.code(result.status).send(normalizeErrorPayload(result.body));
    return reply.code(200).send(normalizePageList(result.body));
  });

  app.get("/page/:slug", { schema: { response: { 200: mobilePageViewPayload, 403: mobileAccessErrorPayload, 404: mobileAccessErrorPayload, 503: mobileAccessErrorPayload, "4xx": mobileAccessErrorPayload, "5xx": mobileAccessErrorPayload } } }, async (request, reply) => {
    const params = recordValue(request.params);
    const slug = stringValue(params.slug) ?? "";
    const result = await pagingApiClient.get(`/page/${encodeURIComponent(slug)}`, forwardedHeaders(request as { headers: Record<string, unknown> }));
    if (result.status < 200 || result.status >= 300) return reply.code(result.status).send(normalizeErrorPayload(result.body));
    return reply.code(200).send(normalizePageView(result.body, slug));
  });

  app.get("/page/:slug/revision/:revisionNumber", { schema: { response: { 200: mobilePageViewPayload, 403: mobileAccessErrorPayload, 404: mobileAccessErrorPayload, 503: mobileAccessErrorPayload, "4xx": mobileAccessErrorPayload, "5xx": mobileAccessErrorPayload } } }, async (request, reply) => {
    const params = recordValue(request.params);
    const slug = stringValue(params.slug) ?? "";
    const revisionNumber = encodeURIComponent(stringValue(params.revisionNumber) ?? "");
    const result = await pagingApiClient.get(`/page/${encodeURIComponent(slug)}?revision=${revisionNumber}`, forwardedHeaders(request as { headers: Record<string, unknown> }));
    if (result.status < 200 || result.status >= 300) return reply.code(result.status).send(normalizeErrorPayload(result.body));
    return reply.code(200).send(normalizePageView(result.body, slug));
  });

  app.post("/page/:slug/accept", { schema: { body: mobilePageAcceptanceRequest, response: { 200: mobilePageAcceptancePayload, 403: mobileAccessErrorPayload, 404: mobileAccessErrorPayload, 409: mobileAccessErrorPayload, 422: mobileAccessErrorPayload, 503: mobileAccessErrorPayload, "4xx": mobileAccessErrorPayload, "5xx": mobileAccessErrorPayload } } }, async (request, reply) => {
    const params = recordValue(request.params);
    const slug = stringValue(params.slug) ?? "";
    const result = await pagingApiClient.post(`/api/page/${encodeURIComponent(slug)}/accept`, request.body, forwardedHeaders(request as { headers: Record<string, unknown> }));
    if (result.status < 200 || result.status >= 300) return reply.code(result.status).send(normalizeErrorPayload(result.body));
    return reply.code(200).send(normalizeAcceptance(result.body, slug));
  });
}
