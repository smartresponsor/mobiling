const stringField = (minLength = 1) => ({ type: "string", minLength });
const nullableStringField = (minLength = 1) => ({ anyOf: [stringField(minLength), { type: "null" }] });
const payloadField = {
    type: "object",
    additionalProperties: true,
};
const pageActionPayload = {
    type: "object",
    additionalProperties: true,
    required: ["key", "label", "enabled"],
    properties: {
        key: stringField(1),
        label: stringField(1),
        enabled: { type: "boolean" },
        route: nullableStringField(1),
        action: nullableStringField(1),
    },
};
const pageSummaryPayload = {
    type: "object",
    additionalProperties: true,
    required: ["code", "slug", "title"],
    properties: {
        code: stringField(1),
        slug: stringField(1),
        title: stringField(1),
        kind: nullableStringField(1),
        status: nullableStringField(1),
        updatedAt: nullableStringField(1),
    },
};
export const mobilePageListPayload = {
    type: "object",
    additionalProperties: true,
    required: ["pages", "payload"],
    properties: {
        pages: { type: "array", items: pageSummaryPayload },
        payload: payloadField,
    },
};
export const mobilePageViewPayload = {
    type: "object",
    additionalProperties: true,
    required: ["code", "slug", "title", "bodyText", "payload"],
    properties: {
        code: stringField(1),
        slug: stringField(1),
        title: stringField(1),
        kind: nullableStringField(1),
        status: nullableStringField(1),
        revisionNumber: { anyOf: [{ type: "integer", minimum: 0 }, { type: "null" }] },
        bodyHtml: nullableStringField(1),
        bodyText: stringField(0),
        checksum: nullableStringField(1),
        renderHints: payloadField,
        publishedAt: nullableStringField(1),
        updatedAt: nullableStringField(1),
        acceptanceRequired: { type: "boolean" },
        accepted: { type: "boolean" },
        actions: { type: "array", items: pageActionPayload },
        payload: payloadField,
    },
};
export const mobilePageAcceptanceRequest = {
    type: "object",
    additionalProperties: true,
    required: ["revisionNumber", "checksum"],
    properties: {
        revisionNumber: { type: "integer", minimum: 0 },
        checksum: stringField(1),
        deviceContext: payloadField,
    },
};
export const mobilePageAcceptancePayload = {
    type: "object",
    additionalProperties: true,
    required: ["status", "slug", "accepted", "payload"],
    properties: {
        status: stringField(1),
        slug: stringField(1),
        revisionNumber: { anyOf: [{ type: "integer", minimum: 0 }, { type: "null" }] },
        checksum: nullableStringField(1),
        accepted: { type: "boolean" },
        acceptedAt: nullableStringField(1),
        payload: payloadField,
    },
};
