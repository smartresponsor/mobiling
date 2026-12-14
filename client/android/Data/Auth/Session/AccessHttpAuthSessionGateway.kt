package app.mobiling.client.data.auth.session

import app.mobiling.client.contract.auth.session.AccessAuthSessionPayload
import app.mobiling.client.contract.auth.session.AccessConfirmVerificationRequest
import app.mobiling.client.contract.auth.session.AccessRegisterAuthRequest
import app.mobiling.client.contract.auth.session.AccessRequestRecoveryRequest
import app.mobiling.client.contract.auth.session.AccessResetRecoveryRequest
import app.mobiling.client.contract.auth.session.AccessStartAuthRequest
import app.mobiling.client.contract.auth.session.AccessVerifySecondFactorRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.time.Instant
import java.time.OffsetDateTime

class AccessHttpAuthSessionGateway(
    private val baseUrl: String,
    private val tokenStore: AccessTokenStore,
    private val client: OkHttpClient = OkHttpClient(),
) : AccessAuthSessionGateway {
    private val jsonMediaType = "application/json".toMediaType()

    override suspend fun startAuth(request: AccessStartAuthRequest): AccessAuthSessionPayload = sendSessionRequest(
        method = "POST",
        path = "/access/signin",
        body = JSONObject()
            .put("email", request.login)
            .put("password", request.password),
    )

    override suspend fun registerAuth(request: AccessRegisterAuthRequest): AccessAuthSessionPayload = sendSessionRequest(
        method = "POST",
        path = "/access/register",
        body = JSONObject()
            .put("displayName", request.displayName)
            .put("email", request.email)
            .put("password", request.password),
    )

    override suspend fun restoreAuth(): AccessAuthSessionPayload {
        val stored = tokenStore.read()
        val pendingPayload = pendingPayload(stored)
        if (pendingPayload != null) {
            return pendingPayload
        }

        if (shouldRefresh(stored)) {
            val refreshToken = stored.refreshToken
            if (!refreshToken.isNullOrBlank()) {
                refresh(refreshToken)
            }
        }

        return sendSessionRequest(
            method = "GET",
            path = "/access/session",
            body = null,
        )
    }

    override suspend fun logoutAuth() {
        try {
            sendSessionRequest(
                method = "POST",
                path = "/access/logout",
                body = null,
            )
        } finally {
            tokenStore.clear()
        }
    }

    override suspend fun resendVerification(): AccessAuthSessionPayload = sendSessionRequest(
        method = "POST",
        path = "/access/verification/resend",
        body = JSONObject().put("pendingToken", tokenStore.read().pendingToken),
    )

    override suspend fun confirmVerification(request: AccessConfirmVerificationRequest): AccessAuthSessionPayload = sendSessionRequest(
        method = "POST",
        path = "/access/verification/confirm",
        body = JSONObject()
            .put("code", request.code)
            .put("pendingToken", tokenStore.read().pendingToken),
    )

    override suspend fun challengeSecondFactor(): AccessAuthSessionPayload = sendSessionRequest(
        method = "POST",
        path = "/access/second-factor/challenge",
        body = JSONObject().put("pendingToken", tokenStore.read().pendingToken),
    )

    override suspend fun verifySecondFactor(request: AccessVerifySecondFactorRequest): AccessAuthSessionPayload = sendSessionRequest(
        method = "POST",
        path = "/access/second-factor/verify",
        body = JSONObject()
            .put("code", request.code)
            .put("pendingToken", tokenStore.read().pendingToken),
    )

    override suspend fun requestPasskeyRegistrationOptions(): String = sendJsonRequest(
        path = "/access/passkeys/registration/options",
        body = null,
    )

    override suspend fun completePasskeyRegistration(name: String, credentialJson: String) {
        sendJsonRequest(
            path = "/access/passkeys/registration/complete",
            body = JSONObject()
                .put("name", name)
                .put("credential", JSONObject(credentialJson)),
        )
    }

    override suspend fun requestPasskeyAuthenticationOptions(): String = sendJsonRequest(
        path = "/access/passkeys/authentication/options",
        body = null,
    )

    override suspend fun completePasskeyAuthentication(credentialJson: String): AccessAuthSessionPayload = sendSessionRequest(
        method = "POST",
        path = "/access/passkeys/authentication/complete",
        body = JSONObject().put("credential", JSONObject(credentialJson)),
    )

    override suspend fun requestRecovery(request: AccessRequestRecoveryRequest): AccessAuthSessionPayload = sendSessionRequest(
        method = "POST",
        path = "/access/recovery/request",
        body = JSONObject().put("email", request.email),
    )

    override suspend fun resetRecovery(request: AccessResetRecoveryRequest): AccessAuthSessionPayload = sendSessionRequest(
        method = "POST",
        path = "/access/recovery/reset",
        body = JSONObject()
            .put("email", request.email)
            .put("code", request.code)
            .put("password", request.password),
    )

    private suspend fun sendJsonRequest(path: String, body: JSONObject?): String = withContext(Dispatchers.IO) {
        val stored = tokenStore.read()
        val requestBuilder = Request.Builder()
            .url(normalizedBaseUrl() + path)
            .header("Accept", "application/json")
            .header("X-Device-Name", "Android")

        stored.accessToken?.takeIf { it.isNotBlank() }?.let {
            requestBuilder.header("Authorization", "Bearer $it")
        }

        if (body == null) {
            requestBuilder.post(ByteArray(0).toRequestBody(null))
        } else {
            requestBuilder.post(body.toString().toRequestBody(jsonMediaType))
        }

        client.newCall(requestBuilder.build()).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException(errorMessage(responseBody, response.code))
            }

            return@withContext responseBody
        }
    }

    private suspend fun sendSessionRequest(
        method: String,
        path: String,
        body: JSONObject?,
        allowRefresh: Boolean = true,
    ): AccessAuthSessionPayload = withContext(Dispatchers.IO) {
        val stored = tokenStore.read()
        val requestBuilder = Request.Builder()
            .url(normalizedBaseUrl() + path)
            .header("Accept", "application/json")
            .header("X-Device-Name", "Android")

        stored.accessToken?.takeIf { it.isNotBlank() }?.let {
            requestBuilder.header("Authorization", "Bearer $it")
        }

        if (body == null) {
            when (method) {
                "GET" -> requestBuilder.get()
                "POST" -> requestBuilder.post(ByteArray(0).toRequestBody(null))
                else -> throw IllegalArgumentException("Unsupported auth session method: $method")
            }
        } else {
            requestBuilder.post(body.toString().toRequestBody(jsonMediaType))
        }

        client.newCall(requestBuilder.build()).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()
            if (response.code == 401 && allowRefresh && path != "/access/refresh") {
                val refreshToken = stored.refreshToken
                if (!refreshToken.isNullOrBlank()) {
                    refresh(refreshToken)
                    return@withContext sendSessionRequest(method, path, body, allowRefresh = false)
                }
            }
            if (!response.isSuccessful) {
                if (response.code == 401) tokenStore.clear()
                throw IllegalStateException(errorMessage(responseBody, response.code))
            }

            return@withContext payloadFrom(responseBody).also(::persist)
        }
    }

    private suspend fun refresh(refreshToken: String) {
        sendSessionRequest(
            method = "POST",
            path = "/access/refresh",
            body = JSONObject().put("refreshToken", refreshToken),
            allowRefresh = false,
        )
    }

    private fun payloadFrom(responseBody: String): AccessAuthSessionPayload {
        if (responseBody.isBlank()) {
            return AccessAuthSessionPayload(
                status = "unauthenticated",
                sessionId = null,
                vendorId = null,
                userUuid = null,
                accessToken = null,
                refreshToken = null,
                expiresAt = null,
                pendingToken = null,
                authenticated = false,
                requiresVerification = false,
                requiresSecondFactor = false,
            )
        }

        val json = JSONObject(responseBody)
        val identity = json.optJSONObject("identity")
        val authenticated = identity != null
        val vendorId = identity?.optString("vendorId")?.trim().takeUnless { it.isNullOrBlank() }
        val userUuid = identity?.optString("accountId")?.trim().takeUnless { it.isNullOrBlank() }

        return AccessAuthSessionPayload(
            status = json.optString("status", if (authenticated) "authenticated" else "unauthenticated"),
            sessionId = null,
            vendorId = vendorId,
            userUuid = userUuid,
            accessToken = json.optString("accessToken").trim().takeIf { it.isNotEmpty() && it != "null" },
            refreshToken = json.optString("refreshToken").trim().takeIf { it.isNotEmpty() && it != "null" },
            expiresAt = json.optString("expiresAt").trim().takeIf { it.isNotEmpty() && it != "null" },
            pendingToken = json.optString("pendingToken").trim().takeIf { it.isNotEmpty() && it != "null" },
            authenticated = authenticated,
            requiresVerification = json.optBoolean("requiresVerification", false),
            requiresSecondFactor = json.optBoolean("requiresSecondFactor", false),
        )
    }

    private fun persist(payload: AccessAuthSessionPayload) {
        if (!payload.authenticated && payload.pendingToken == null) {
            tokenStore.clear()
            return
        }
        val previous = tokenStore.read()
        tokenStore.write(
            AccessStoredTokenState(
                status = payload.status,
                accessToken = payload.accessToken ?: previous.accessToken.takeIf { payload.authenticated },
                refreshToken = payload.refreshToken ?: previous.refreshToken.takeIf { payload.authenticated },
                expiresAt = payload.expiresAt ?: previous.expiresAt,
                pendingToken = payload.pendingToken,
            ),
        )
    }

    private fun pendingPayload(stored: AccessStoredTokenState): AccessAuthSessionPayload? {
        val pendingToken = stored.pendingToken?.takeIf { it.isNotBlank() } ?: return null
        val status = stored.status ?: return null
        if (status != "verification_pending" && status != "second_factor_pending") return null
        val expiresAt = stored.expiresAt ?: return null
        val expiry = runCatching { OffsetDateTime.parse(expiresAt).toInstant() }.getOrNull() ?: return null
        if (expiry <= Instant.now()) return null

        return AccessAuthSessionPayload(
            status = status,
            sessionId = null,
            vendorId = null,
            accessToken = null,
            refreshToken = stored.refreshToken,
            expiresAt = stored.expiresAt,
            pendingToken = pendingToken,
            authenticated = false,
            requiresVerification = status == "verification_pending",
            requiresSecondFactor = status == "second_factor_pending",
        )
    }

    private fun shouldRefresh(stored: AccessStoredTokenState): Boolean {
        if (stored.refreshToken.isNullOrBlank()) return false
        val expiresAt = stored.expiresAt ?: return stored.accessToken.isNullOrBlank()
        val expiry = runCatching { OffsetDateTime.parse(expiresAt).toInstant() }.getOrNull() ?: return true
        return expiry <= Instant.now().plusSeconds(60)
    }

    private fun errorMessage(responseBody: String, statusCode: Int): String {
        if (responseBody.isBlank()) {
            return "Mobile access request failed with HTTP $statusCode."
        }

        return try {
            val json = JSONObject(responseBody)
            val code = json.optString("code", "mobile_access_error")
            val message = json.optString("message", "Mobile access request failed.")
            "$code: $message"
        } catch (_: Exception) {
            "Mobile access request failed with HTTP $statusCode."
        }
    }

    private fun normalizedBaseUrl(): String = baseUrl.trimEnd('/')
}
