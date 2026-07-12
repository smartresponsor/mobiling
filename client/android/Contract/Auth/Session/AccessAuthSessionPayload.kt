package app.mobiling.client.contract.auth.session

data class AccessAuthSessionPayload(
    val status: String,
    val sessionId: String?,
    val vendorId: String?,
    val accessToken: String?,
    val refreshToken: String?,
    val expiresAt: String?,
    val pendingToken: String?,
    val authenticated: Boolean,
    val requiresVerification: Boolean,
    val requiresSecondFactor: Boolean,
)
