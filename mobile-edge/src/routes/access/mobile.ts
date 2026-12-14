import type { FastifyInstance, FastifyReply } from "fastify";
import { mobileAccessErrorPayload } from "../../contract/access/error.js";
import { mobileAccessPasskeyPayload } from "../../contract/access/passkey.js";
import {
  mobileAccessPasskeyAuthenticationCompleteRequest,
  mobileAccessPasskeyRegistrationCompleteRequest,
  mobileAccessPendingRequest,
  mobileAccessRecoveryRequest,
  mobileAccessRecoveryResetRequest,
  mobileAccessRefreshRequest,
  mobileAccessRegisterRequest,
  mobileAccessSecondFactorVerifyRequest,
  mobileAccessSignInRequest,
  mobileAccessVerificationConfirmRequest,
} from "../../contract/access/request.js";
import { mobileAccessSessionPayload } from "../../contract/access/session.js";
import {
  AccessingApiClient,
  type AccessingApiErrorPayload,
  type AccessingApiSessionPayload,
} from "../../client/accessing/accessingApiClient.js";

const accessingApiClient = new AccessingApiClient();

function forwardedHeaders(request: { headers: Record<string, unknown> }): Record<string, string> {
  const headers: Record<string, string> = {};
  const cookie = request.headers.cookie;
  const authorization = request.headers.authorization;
  const applicationKey = request.headers["x-application-key"];
  const applicationEnvironment = request.headers["x-application-environment"];
  const deviceName = request.headers["x-device-name"];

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

  if ("string" === typeof deviceName && "" !== deviceName.trim()) {
    headers["x-device-name"] = deviceName.trim();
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

function normalizeFieldErrors(fieldErrors: unknown): Record<string, string[]> | null {
  if (!isRecord(fieldErrors)) {
    return null;
  }

  const normalized: Record<string, string[]> = {};

  for (const [field, messages] of Object.entries(fieldErrors)) {
    if (!Array.isArray(messages)) {
      continue;
    }

    const normalizedMessages = messages
      .map((message) => ("string" === typeof message ? message.trim() : ""))
      .filter((message) => "" !== message);

    if (normalizedMessages.length > 0) {
      normalized[field] = normalizedMessages;
    }
  }

  return Object.keys(normalized).length > 0 ? normalized : null;
}

function normalizeIdentity(identity: unknown): AccessingApiSessionPayload["identity"] {
  if (!isRecord(identity)) {
    return null;
  }

  const vendorId = stringValue(identity.vendorId ?? identity.userId);
  const userUuid = stringValue(identity.userUuid);
  const displayName = stringValue(identity.displayName);
  const email = stringValue(identity.email);

  if (null === vendorId || null === displayName || null === email) {
    return null;
  }

  return {
    vendorId,
    accountId: userUuid,
    displayName,
    email,
    emailVerified: Boolean(identity.emailVerified),
    secondFactorEnabled: Boolean(identity.secondFactorEnabled),
  };
}

function normalizeSessionPayload(body: unknown): AccessingApiSessionPayload {
  if (!isRecord(body)) {
    return {
      status: "unauthenticated",
      identity: null,
      accessToken: null,
      refreshToken: null,
      expiresAt: null,
      pendingToken: null,
      requiresVerification: false,
      requiresSecondFactor: false,
    };
  }

  return {
    status: "string" === typeof body.status && "" !== body.status.trim() ? body.status.trim() : "unauthenticated",
    identity: normalizeIdentity(body.identity),
    accessToken: stringValue(body.accessToken),
    refreshToken: stringValue(body.refreshToken),
    expiresAt: stringValue(body.expiresAt),
    pendingToken: stringValue(body.pendingToken),
    requiresVerification: Boolean(body.requiresVerification),
    requiresSecondFactor: Boolean(body.requiresSecondFactor),
  };
}

function normalizeErrorPayload(body: unknown): AccessingApiErrorPayload {
  if (isRecord(body) && "string" === typeof body.code && "string" === typeof body.message) {
    const fieldErrors = normalizeFieldErrors(body.fieldErrors);

    return {
      code: body.code,
      message: body.message,
      ...(null !== fieldErrors ? { fieldErrors } : {}),
    };
  }

  return {
    code: "accessing_api_error",
    message: "Accessing API returned an unexpected response.",
  };
}

function proxyPayload(status: number, body: unknown): AccessingApiSessionPayload | AccessingApiErrorPayload {
  if (status >= 200 && status < 300) {
    return normalizeSessionPayload(body);
  }

  return normalizeErrorPayload(body);
}

function proxyPasskeyPayload(status: number, body: unknown): unknown {
  if (status >= 200 && status < 300) {
    return isRecord(body) ? body : {};
  }

  return normalizeErrorPayload(body);
}

function applySessionTransport(reply: FastifyReply, responseCookie: string[]): void {
  if (responseCookie.length < 1) {
    return;
  }

  reply.header("set-cookie", responseCookie);
}

function mobileAccessRequestSchemas() {
  return {
    signin: {
      body: mobileAccessSignInRequest.body,
      response: {
        202: mobileAccessSessionPayload,
        401: mobileAccessErrorPayload,
        423: mobileAccessErrorPayload,
        429: mobileAccessErrorPayload,
        500: mobileAccessErrorPayload,
        503: mobileAccessErrorPayload, "4xx": mobileAccessErrorPayload, "5xx": mobileAccessErrorPayload,
      },
    },
    register: {
      body: mobileAccessRegisterRequest.body,
      response: {
        201: mobileAccessSessionPayload,
        409: mobileAccessErrorPayload,
        500: mobileAccessErrorPayload,
        503: mobileAccessErrorPayload, "4xx": mobileAccessErrorPayload, "5xx": mobileAccessErrorPayload,
      },
    },
    refresh: {
      body: mobileAccessRefreshRequest.body,
      response: {
        200: mobileAccessSessionPayload,
        401: mobileAccessErrorPayload,
        422: mobileAccessErrorPayload,
        500: mobileAccessErrorPayload,
        503: mobileAccessErrorPayload, "4xx": mobileAccessErrorPayload, "5xx": mobileAccessErrorPayload,
      },
    },
    logout: {
      response: {
        200: mobileAccessSessionPayload,
        500: mobileAccessErrorPayload,
        503: mobileAccessErrorPayload, "4xx": mobileAccessErrorPayload, "5xx": mobileAccessErrorPayload,
      },
    },
    session: {
      response: {
        200: mobileAccessSessionPayload,
        500: mobileAccessErrorPayload,
        503: mobileAccessErrorPayload, "4xx": mobileAccessErrorPayload, "5xx": mobileAccessErrorPayload,
      },
    },
    verificationResend: {
      body: mobileAccessPendingRequest.body,
      response: {
        202: mobileAccessSessionPayload,
        400: mobileAccessErrorPayload,
        401: mobileAccessErrorPayload,
        404: mobileAccessErrorPayload,
        409: mobileAccessErrorPayload,
        429: mobileAccessErrorPayload,
        500: mobileAccessErrorPayload,
        503: mobileAccessErrorPayload, "4xx": mobileAccessErrorPayload, "5xx": mobileAccessErrorPayload,
      },
    },
    verificationConfirm: {
      body: mobileAccessVerificationConfirmRequest.body,
      response: {
        200: mobileAccessSessionPayload,
        202: mobileAccessSessionPayload,
        400: mobileAccessErrorPayload,
        401: mobileAccessErrorPayload,
        404: mobileAccessErrorPayload,
        409: mobileAccessErrorPayload,
        422: mobileAccessErrorPayload,
        429: mobileAccessErrorPayload,
        500: mobileAccessErrorPayload,
        503: mobileAccessErrorPayload, "4xx": mobileAccessErrorPayload, "5xx": mobileAccessErrorPayload,
      },
    },
    secondFactorChallenge: {
      body: mobileAccessPendingRequest.body,
      response: {
        202: mobileAccessSessionPayload,
        400: mobileAccessErrorPayload,
        401: mobileAccessErrorPayload,
        404: mobileAccessErrorPayload,
        409: mobileAccessErrorPayload,
        429: mobileAccessErrorPayload,
        500: mobileAccessErrorPayload,
        503: mobileAccessErrorPayload, "4xx": mobileAccessErrorPayload, "5xx": mobileAccessErrorPayload,
      },
    },
    secondFactorVerify: {
      body: mobileAccessSecondFactorVerifyRequest.body,
      response: {
        200: mobileAccessSessionPayload,
        202: mobileAccessSessionPayload,
        400: mobileAccessErrorPayload,
        401: mobileAccessErrorPayload,
        404: mobileAccessErrorPayload,
        409: mobileAccessErrorPayload,
        422: mobileAccessErrorPayload,
        429: mobileAccessErrorPayload,
        500: mobileAccessErrorPayload,
        503: mobileAccessErrorPayload, "4xx": mobileAccessErrorPayload, "5xx": mobileAccessErrorPayload,
      },
    },
    passkeyRegistrationOptions: {
      response: {
        200: mobileAccessPasskeyPayload,
        401: mobileAccessErrorPayload,
        503: mobileAccessErrorPayload, "4xx": mobileAccessErrorPayload, "5xx": mobileAccessErrorPayload,
      },
    },
    passkeyRegistrationComplete: {
      body: mobileAccessPasskeyRegistrationCompleteRequest.body,
      response: {
        201: mobileAccessPasskeyPayload,
        401: mobileAccessErrorPayload,
        422: mobileAccessErrorPayload,
        503: mobileAccessErrorPayload, "4xx": mobileAccessErrorPayload, "5xx": mobileAccessErrorPayload,
      },
    },
    passkeyAuthenticationOptions: {
      response: {
        200: mobileAccessPasskeyPayload,
        503: mobileAccessErrorPayload, "4xx": mobileAccessErrorPayload, "5xx": mobileAccessErrorPayload,
      },
    },
    passkeyAuthenticationComplete: {
      body: mobileAccessPasskeyAuthenticationCompleteRequest.body,
      response: {
        200: mobileAccessSessionPayload,
        401: mobileAccessErrorPayload,
        422: mobileAccessErrorPayload,
        503: mobileAccessErrorPayload, "4xx": mobileAccessErrorPayload, "5xx": mobileAccessErrorPayload,
      },
    },
    recoveryRequest: {
      body: mobileAccessRecoveryRequest.body,
      response: {
        202: mobileAccessSessionPayload,
        400: mobileAccessErrorPayload,
        404: mobileAccessErrorPayload,
        409: mobileAccessErrorPayload,
        429: mobileAccessErrorPayload,
        500: mobileAccessErrorPayload,
        503: mobileAccessErrorPayload, "4xx": mobileAccessErrorPayload, "5xx": mobileAccessErrorPayload,
      },
    },
    recoveryReset: {
      body: mobileAccessRecoveryResetRequest.body,
      response: {
        202: mobileAccessSessionPayload,
        400: mobileAccessErrorPayload,
        401: mobileAccessErrorPayload,
        404: mobileAccessErrorPayload,
        409: mobileAccessErrorPayload,
        422: mobileAccessErrorPayload,
        429: mobileAccessErrorPayload,
        500: mobileAccessErrorPayload,
        503: mobileAccessErrorPayload, "4xx": mobileAccessErrorPayload, "5xx": mobileAccessErrorPayload,
      },
    },
  } as const;
}

export default async function route(app: FastifyInstance): Promise<void> {
  const schemas = mobileAccessRequestSchemas();

  app.post("/access/signin", { schema: schemas.signin }, async (request, reply) => {
    const result = await accessingApiClient.signIn(request.body as { email: string; password: string }, forwardedHeaders(request as { headers: Record<string, unknown> }));
    applySessionTransport(reply, result.responseCookie);
    return reply.code(result.status).send(proxyPayload(result.status, result.body));
  });

  app.post("/access/register", { schema: schemas.register }, async (request, reply) => {
    const body = request.body as { displayName: string; email: string; password: string };
    const result = await accessingApiClient.register(
      {
        displayName: body.displayName,
        email: body.email,
        password: body.password,
      },
      forwardedHeaders(request as { headers: Record<string, unknown> }),
    );

    applySessionTransport(reply, result.responseCookie);
    return reply.code(result.status).send(proxyPayload(result.status, result.body));
  });

  app.post("/access/refresh", { schema: schemas.refresh }, async (request, reply) => {
    const body = request.body as { refreshToken: string };
    const result = await accessingApiClient.refresh(
      body,
      forwardedHeaders(request as { headers: Record<string, unknown> }),
    );

    applySessionTransport(reply, result.responseCookie);
    return reply.code(result.status).send(proxyPayload(result.status, result.body));
  });

  app.post("/access/logout", { schema: schemas.logout }, async (request, reply) => {
    const result = await accessingApiClient.logout(forwardedHeaders(request as { headers: Record<string, unknown> }));
    applySessionTransport(reply, result.responseCookie);
    return reply.code(result.status).send(proxyPayload(result.status, result.body));
  });

  app.get("/access/session", { schema: schemas.session }, async (request, reply) => {
    const result = await accessingApiClient.session(forwardedHeaders(request as { headers: Record<string, unknown> }));
    applySessionTransport(reply, result.responseCookie);
    return reply.code(result.status).send(proxyPayload(result.status, result.body));
  });

  app.post("/access/verification/resend", { schema: schemas.verificationResend, preValidation: async request => { if (request.body === undefined) request.body = {}; } }, async (request, reply) => {
    const body = (request.body ?? {}) as { pendingToken?: string };
    const result = await accessingApiClient.resendVerification(
      body,
      forwardedHeaders(request as { headers: Record<string, unknown> }),
    );
    applySessionTransport(reply, result.responseCookie);
    return reply.code(result.status).send(proxyPayload(result.status, result.body));
  });

  app.post("/access/verification/confirm", { schema: schemas.verificationConfirm }, async (request, reply) => {
    const body = request.body as { code: string; pendingToken?: string };
    const result = await accessingApiClient.confirmVerification(
      { code: body.code, pendingToken: body.pendingToken },
      forwardedHeaders(request as { headers: Record<string, unknown> }),
    );

    applySessionTransport(reply, result.responseCookie);
    return reply.code(result.status).send(proxyPayload(result.status, result.body));
  });

  app.post("/access/second-factor/challenge", { schema: schemas.secondFactorChallenge, preValidation: async request => { if (request.body === undefined) request.body = {}; } }, async (request, reply) => {
    const body = (request.body ?? {}) as { pendingToken?: string };
    const result = await accessingApiClient.challengeSecondFactor(
      body,
      forwardedHeaders(request as { headers: Record<string, unknown> }),
    );
    applySessionTransport(reply, result.responseCookie);
    return reply.code(result.status).send(proxyPayload(result.status, result.body));
  });

  app.post("/access/second-factor/verify", { schema: schemas.secondFactorVerify }, async (request, reply) => {
    const body = request.body as { code: string; pendingToken?: string };
    const result = await accessingApiClient.verifySecondFactor(
      { code: body.code, pendingToken: body.pendingToken },
      forwardedHeaders(request as { headers: Record<string, unknown> }),
    );

    applySessionTransport(reply, result.responseCookie);
    return reply.code(result.status).send(proxyPayload(result.status, result.body));
  });

  app.post("/access/passkeys/registration/options", { schema: schemas.passkeyRegistrationOptions }, async (request, reply) => {
    const result = await accessingApiClient.passkeyRegistrationOptions(forwardedHeaders(request as { headers: Record<string, unknown> }));
    return reply.code(result.status).send(proxyPasskeyPayload(result.status, result.body));
  });

  app.post("/access/passkeys/registration/complete", { schema: schemas.passkeyRegistrationComplete }, async (request, reply) => {
    const body = request.body as { name: string; credential: Record<string, unknown> };
    const result = await accessingApiClient.passkeyRegistrationComplete(body, forwardedHeaders(request as { headers: Record<string, unknown> }));
    return reply.code(result.status).send(proxyPasskeyPayload(result.status, result.body));
  });

  app.post("/access/passkeys/authentication/options", { schema: schemas.passkeyAuthenticationOptions }, async (request, reply) => {
    const result = await accessingApiClient.passkeyAuthenticationOptions(forwardedHeaders(request as { headers: Record<string, unknown> }));
    return reply.code(result.status).send(proxyPasskeyPayload(result.status, result.body));
  });

  app.post("/access/passkeys/authentication/complete", { schema: schemas.passkeyAuthenticationComplete }, async (request, reply) => {
    const body = request.body as { credential: Record<string, unknown> };
    const result = await accessingApiClient.passkeyAuthenticationComplete(body, forwardedHeaders(request as { headers: Record<string, unknown> }));
    return reply.code(result.status).send(proxyPayload(result.status, result.body));
  });

  app.post("/access/recovery/request", { schema: schemas.recoveryRequest }, async (request, reply) => {
    const body = request.body as { email: string };
    const result = await accessingApiClient.requestRecovery(
      { email: body.email },
      forwardedHeaders(request as { headers: Record<string, unknown> }),
    );

    applySessionTransport(reply, result.responseCookie);
    return reply.code(result.status).send(proxyPayload(result.status, result.body));
  });

  app.post("/access/recovery/reset", { schema: schemas.recoveryReset }, async (request, reply) => {
    const body = request.body as { email: string; code: string; password: string };
    const result = await accessingApiClient.resetRecovery(
      body,
      forwardedHeaders(request as { headers: Record<string, unknown> }),
    );

    applySessionTransport(reply, result.responseCookie);
    return reply.code(result.status).send(proxyPayload(result.status, result.body));
  });
}