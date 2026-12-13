const stringField = (minLength = 1) => ({ type: "string", minLength } as const);
const nullableStringField = (minLength = 1) => ({ anyOf: [stringField(minLength), { type: "null" }] } as const);

const openObject = {
  type: "object",
  additionalProperties: true,
} as const;

export const mobileVendorRuntimePayload = {
  type: "object",
  additionalProperties: false,
  required: [
    "vendorId",
    "financeStatus",
    "operationalStatus",
    "integrationStatus",
    "alertCount",
    "readyForOperations",
    "finance",
    "status",
    "integration",
    "payload",
  ],
  properties: {
    vendorId: stringField(1),
    financeStatus: nullableStringField(1),
    operationalStatus: nullableStringField(1),
    integrationStatus: nullableStringField(1),
    alertCount: { type: "integer", minimum: 0 },
    readyForOperations: { type: "boolean" },
    finance: openObject,
    status: openObject,
    integration: openObject,
    payload: openObject,
  },
} as const;
