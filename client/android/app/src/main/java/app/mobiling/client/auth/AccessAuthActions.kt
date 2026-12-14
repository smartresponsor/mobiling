package app.mobiling.client.auth

import app.mobiling.client.contract.auth.session.AccessAuthSessionPayload
import app.mobiling.client.contract.auth.session.AccessConfirmVerificationRequest
import app.mobiling.client.contract.auth.session.AccessRegisterAuthRequest
import app.mobiling.client.contract.auth.session.AccessRequestRecoveryRequest
import app.mobiling.client.contract.auth.session.AccessResetRecoveryRequest
import app.mobiling.client.contract.auth.session.AccessStartAuthRequest
import app.mobiling.client.contract.auth.session.AccessVerifySecondFactorRequest

interface AccessAuthActions {
    suspend fun start(request: AccessStartAuthRequest): AccessAuthSessionPayload
    suspend fun register(request: AccessRegisterAuthRequest): AccessAuthSessionPayload
    suspend fun restore(): AccessAuthSessionPayload
    suspend fun logout()
    suspend fun resendVerification(): AccessAuthSessionPayload
    suspend fun confirmVerification(request: AccessConfirmVerificationRequest): AccessAuthSessionPayload
    suspend fun challengeSecondFactor(): AccessAuthSessionPayload
    suspend fun verifySecondFactor(request: AccessVerifySecondFactorRequest): AccessAuthSessionPayload
    suspend fun requestRecovery(request: AccessRequestRecoveryRequest): AccessAuthSessionPayload
    suspend fun resetRecovery(request: AccessResetRecoveryRequest): AccessAuthSessionPayload
    suspend fun signInWithPasskey(): AccessAuthSessionPayload
    suspend fun registerPasskey(name: String)
}

internal fun Throwable.safeAccessMessage(fallback: String): String {
    val candidate = message?.substringBefore('\n')?.trim().orEmpty()
    return candidate.takeIf { it.isNotBlank() && it.length <= 240 } ?: fallback
}
