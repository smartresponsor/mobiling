import { mobileAccessErrorPayload } from "../../contract/access/error.js";
import { mobileVendorProfilePayload, mobileVendorProfileUpdateRequest } from "../../contract/vendor/profile.js";
import { VendoringApiClient } from "../../client/vendoring/vendoringApiClient.js";
const vendoringApiClient = new VendoringApiClient();
function forwardedHeaders(request) {
    const headers = {};
    const cookie = request.headers.cookie;
    const authorization = request.headers.authorization;
    if ("string" === typeof cookie && "" !== cookie.trim()) {
        headers.cookie = cookie.trim();
    }
    if ("string" === typeof authorization && "" !== authorization.trim()) {
        headers.authorization = authorization.trim();
    }
    return headers;
}
function isRecord(value) {
    return null !== value && "object" === typeof value && !Array.isArray(value);
}
function stringValue(value) {
    if ("string" === typeof value && "" !== value.trim()) {
        return value.trim();
    }
    if ("number" === typeof value && Number.isFinite(value)) {
        return String(value);
    }
    return null;
}
function numberValue(value) {
    if ("number" === typeof value && Number.isFinite(value)) {
        return value;
    }
    if ("string" === typeof value && "" !== value.trim()) {
        const numeric = Number(value.trim());
        return Number.isFinite(numeric) ? numeric : null;
    }
    return null;
}
function nestedRecord(source, field) {
    const value = source[field];
    return isRecord(value) ? value : {};
}
function nestedString(source, field) {
    return stringValue(source[field]);
}
function normalizeProfile(vendorId, body) {
    const unwrappedBody = profilePayload(body);
    const root = isRecord(unwrappedBody) ? unwrappedBody : {};
    const profile = nestedRecord(root, "profile");
    const publicProfile = nestedRecord(root, "publicProfile");
    const publication = nestedRecord(root, "publication");
    const avatar = nestedRecord(publicProfile, "avatar");
    const cover = nestedRecord(publicProfile, "cover");
    const completion = numberValue(root.completionPercent);
    return {
        vendorId: stringValue(root.vendorId) ?? vendorId,
        displayName: nestedString(publicProfile, "displayName") ?? nestedString(profile, "displayName") ?? nestedString(publicProfile, "publicName"),
        brandName: stringValue(root.brandName) ?? nestedString(profile, "brandName"),
        status: stringValue(root.vendorStatus) ?? nestedString(profile, "vendorStatus"),
        completionPercent: null === completion ? 0 : Math.max(0, Math.min(100, Math.round(completion))),
        readyForPublishing: true === root.readyForPublishing,
        nextAction: stringValue(root.nextAction),
        avatarUrl: nestedString(avatar, "url"),
        coverUrl: nestedString(cover, "url"),
        about: nestedString(publicProfile, "about") ?? nestedString(profile, "about"),
        website: nestedString(publicProfile, "website") ?? nestedString(profile, "website"),
        publicationStatus: nestedString(publication, "status") ?? nestedString(publicProfile, "status"),
    };
}
function normalizeErrorPayload(body) {
    if (isRecord(body) && "string" === typeof body.code && "string" === typeof body.message) {
        return {
            code: body.code,
            message: body.message,
        };
    }
    if (isRecord(body) && "string" === typeof body.error) {
        return {
            code: body.error,
            message: body.error.replace(/_/g, " "),
        };
    }
    return {
        code: "vendoring_api_error",
        message: "Vendoring API returned an unexpected response.",
    };
}
function nullablePayloadString(source, field) {
    if (!Object.prototype.hasOwnProperty.call(source, field)) {
        return undefined;
    }
    const value = source[field];
    if (null === value) {
        return null;
    }
    return stringValue(value);
}
function normalizeProfileUpdate(body) {
    if (!isRecord(body)) {
        return null;
    }
    const payload = {};
    for (const field of ["displayName", "brandName", "about", "website", "avatarUrl", "coverUrl"]) {
        const value = nullablePayloadString(body, field);
        if (undefined !== value) {
            payload[field] = value;
        }
    }
    return payload;
}
function vendorProfileSchemas() {
    return {
        profile: {
            response: {
                200: mobileVendorProfilePayload,
                400: mobileAccessErrorPayload,
                404: mobileAccessErrorPayload,
                422: mobileAccessErrorPayload,
                500: mobileAccessErrorPayload,
                503: mobileAccessErrorPayload,
            },
        },
        update: {
            body: mobileVendorProfileUpdateRequest,
            response: {
                200: mobileVendorProfilePayload,
                400: mobileAccessErrorPayload,
                404: mobileAccessErrorPayload,
                422: mobileAccessErrorPayload,
                500: mobileAccessErrorPayload,
                503: mobileAccessErrorPayload,
            },
        },
    };
}
export default async function route(app) {
    const schemas = vendorProfileSchemas();
    app.get("/vendor/profile/:vendorId", { schema: schemas.profile }, async (request, reply) => {
        const params = request.params;
        const vendorId = stringValue(params.vendorId);
        if (null === vendorId) {
            return reply.code(400).send({
                code: "invalid_vendor_id",
                message: "Vendor profile request requires a vendor id.",
            });
        }
        const result = await vendoringApiClient.getProfile(vendorId, forwardedHeaders(request));
        if (result.status >= 200 && result.status < 300) {
            return reply.code(200).send(normalizeProfile(vendorId, result.body));
        }
        return reply.code(result.status).send(normalizeErrorPayload(result.body));
    });
    app.post("/vendor/profile/:vendorId", { schema: schemas.update }, async (request, reply) => {
        const params = request.params;
        const vendorId = stringValue(params.vendorId);
        if (null === vendorId) {
            return reply.code(400).send({
                code: "invalid_vendor_id",
                message: "Vendor profile update requires a vendor id.",
            });
        }
        const update = normalizeProfileUpdate(request.body);
        if (null === update) {
            return reply.code(422).send({
                code: "invalid_vendor_profile_update",
                message: "Vendor profile update requires a JSON object.",
            });
        }
        const result = await vendoringApiClient.updateProfile(vendorId, update, forwardedHeaders(request));
        if (result.status >= 200 && result.status < 300) {
            return reply.code(200).send(normalizeProfile(vendorId, result.body));
        }
        return reply.code(result.status).send(normalizeErrorPayload(result.body));
    });
}
function profilePayload(body) {
    if (!isRecord(body)) {
        return body;
    }
    return isRecord(body.data) ? body.data : body;
}
