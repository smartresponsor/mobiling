const stringField = (minLength = 1) => ({ type: "string", minLength });
const nullableStringField = (minLength = 1) => ({ anyOf: [stringField(minLength), { type: "null" }] });
export const mobileVendorPayoutPayload = {
    type: "object",
    additionalProperties: false,
    required: [
        "vendorId",
        "payoutStatus",
        "currency",
        "availableAmount",
        "pendingAmount",
        "payoutAccountLabel",
        "payload",
    ],
    properties: {
        vendorId: stringField(1),
        payoutStatus: nullableStringField(1),
        currency: nullableStringField(1),
        availableAmount: { type: "number" },
        pendingAmount: { type: "number" },
        payoutAccountLabel: nullableStringField(1),
        payload: {
            type: "object",
            additionalProperties: true,
        },
    },
};
export const mobileVendorPayoutRequestHandoffRequest = {
    type: "object",
    additionalProperties: false,
    properties: {
        requestedAmount: { anyOf: [{ type: "number", minimum: 0 }, { type: "null" }] },
        currency: nullableStringField(1),
        note: nullableStringField(1),
    },
};
export const mobileVendorPayoutRequestHandoffPayload = {
    type: "object",
    additionalProperties: false,
    required: ["vendorId", "status", "handoffOwner", "handoffMode", "nextAction", "payload"],
    properties: {
        vendorId: stringField(1),
        status: stringField(1),
        handoffOwner: stringField(1),
        handoffMode: stringField(1),
        nextAction: nullableStringField(1),
        payoutRequestId: nullableStringField(1),
        payload: {
            type: "object",
            additionalProperties: true,
        },
    },
};
