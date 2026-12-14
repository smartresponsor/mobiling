package app.mobiling.client.contract.auth.session

data class AccessAuthSessionPayload(
    val status: String,
    val sessionId: String?,
    val vendorId: String?,
    val userUuid: String? = null,
    val authenticated: Boolean,
    val requiresVerification: Boolean,
    val requiresSecondFactor: Boolean,
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val expiresAt: String? = null,
    val pendingToken: String? = null,
)
