const stringField = (minLength = 1) => ({ type: "string", minLength });
export const mobileAccessSignInRequest = {
    body: {
        type: "object",
        additionalProperties: false,
        required: ["email", "password"],
        properties: {
            email: stringField(3),
            password: stringField(8),
        },
    },
};
export const mobileAccessRegisterRequest = {
    body: {
        type: "object",
        additionalProperties: false,
        required: ["displayName", "email", "password"],
        properties: {
            displayName: stringField(1),
            email: stringField(3),
            password: stringField(8),
        },
    },
};
export const mobileAccessRefreshRequest = {
    body: {
        type: "object",
        additionalProperties: false,
        required: ["refreshToken"],
        properties: {
            refreshToken: stringField(32),
        },
    },
};
export const mobileAccessPendingRequest = {
    body: {
        type: "object",
        additionalProperties: false,
        required: ["pendingToken"],
        properties: {
            pendingToken: stringField(32),
        },
    },
};
export const mobileAccessVerificationConfirmRequest = {
    body: {
        type: "object",
        additionalProperties: false,
        required: ["code", "pendingToken"],
        properties: {
            code: stringField(1),
            pendingToken: stringField(32),
        },
    },
};
export const mobileAccessSecondFactorVerifyRequest = {
    body: {
        type: "object",
        additionalProperties: false,
        required: ["code", "pendingToken"],
        properties: {
            code: stringField(1),
            pendingToken: stringField(32),
        },
    },
};
export const mobileAccessPasskeyRegistrationCompleteRequest = {
    body: {
        type: "object",
        additionalProperties: false,
        required: ["name", "credential"],
        properties: {
            name: stringField(1),
            credential: { type: "object", additionalProperties: true },
        },
    },
};
export const mobileAccessPasskeyAuthenticationCompleteRequest = {
    body: {
        type: "object",
        additionalProperties: false,
        required: ["credential"],
        properties: {
            credential: { type: "object", additionalProperties: true },
        },
    },
};
export const mobileAccessRecoveryRequest = {
    body: {
        type: "object",
        additionalProperties: false,
        required: ["email"],
        properties: {
            email: stringField(3),
        },
    },
};
export const mobileAccessRecoveryResetRequest = {
    body: {
        type: "object",
        additionalProperties: false,
        required: ["email", "code", "password"],
        properties: {
            email: stringField(3),
            code: stringField(1),
            password: stringField(8),
        },
    },
};
