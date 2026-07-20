package app.mobiling.client.access

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import app.mobiling.client.auth.AccessAuthActions
import app.mobiling.client.contract.auth.session.AccessAuthSessionPayload
import app.mobiling.client.contract.auth.session.AccessConfirmVerificationRequest
import app.mobiling.client.contract.auth.session.AccessRegisterAuthRequest
import app.mobiling.client.contract.auth.session.AccessRequestRecoveryRequest
import app.mobiling.client.contract.auth.session.AccessResetRecoveryRequest
import app.mobiling.client.contract.auth.session.AccessStartAuthRequest
import app.mobiling.client.contract.auth.session.AccessVerifySecondFactorRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AccessBehaviorTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun newUserRegistrationRoutesToVerification() {
        val auth = FakeAuthActions(registerPayload = verificationPayload())
        setShell(auth)
        compose.onNodeWithTag("auth.welcome.register").performClick()
        compose.onNodeWithTag("auth.register.company").performTextInput("Example Company")
        compose.onNodeWithTag("auth.register.email").performTextInput("new@example.test")
        compose.onNodeWithTag("auth.register.password").performTextInput("valid-password")
        compose.onNodeWithTag("auth.primary").performClick()
        compose.onNodeWithTag("auth.verification.code").assertIsDisplayed()
        assertEquals("new@example.test", auth.lastRegister?.email)
    }

    @Test
    fun existingUserSignInRoutesToDashboard() {
        val auth = FakeAuthActions(startPayload = authenticatedPayload())
        setShell(auth)
        compose.onNodeWithTag("auth.welcome.signin").performClick()
        compose.onNodeWithTag("auth.signin.email").performTextInput("existing@example.test")
        compose.onNodeWithTag("auth.signin.password").performTextInput("valid-password")
        compose.onNodeWithTag("auth.primary").performClick()
        compose.onNodeWithTag("dashboard.title").assertIsDisplayed()
        assertEquals("existing@example.test", auth.lastStart?.login)
    }

    @Test
    fun invalidCredentialsRenderStatus() {
        val auth = FakeAuthActions(startFailure = IllegalStateException("invalid_credentials: Email or password is incorrect."))
        setShell(auth)
        compose.onNodeWithTag("auth.welcome.signin").performClick()
        compose.onNodeWithTag("auth.signin.email").performTextInput("existing@example.test")
        compose.onNodeWithTag("auth.signin.password").performTextInput("wrong-password")
        compose.onNodeWithTag("auth.primary").performClick()
        compose.onNodeWithTag("auth.status").assertIsDisplayed()
    }

    @Test
    fun verificationConfirmationRoutesToDashboard() {
        val auth = FakeAuthActions(restorePayload = verificationPayload(), confirmPayload = authenticatedPayload())
        setShell(auth)
        compose.onNodeWithTag("auth.verification.code").performTextInput("123456")
        compose.onNodeWithTag("auth.primary").performClick()
        compose.onNodeWithTag("dashboard.title").assertIsDisplayed()
        assertEquals("123456", auth.lastVerification?.code)
    }

    @Test
    fun restoredSessionOpensDashboard() {
        setShell(FakeAuthActions(restorePayload = authenticatedPayload()))
        compose.onNodeWithTag("dashboard.title").assertIsDisplayed()
    }

    @Test
    fun logoutReturnsToWelcome() {
        val auth = FakeAuthActions(restorePayload = authenticatedPayload())
        setShell(auth)
        compose.onNodeWithTag("dashboard.account").performClick()
        compose.onNodeWithTag("navigation.access_sign_out").performClick()
        compose.onNodeWithTag("auth.welcome.signin").assertIsDisplayed()
        assertTrue(auth.logoutCalled)
    }

    private fun setShell(auth: AccessAuthActions) {
        compose.setContent { MaterialTheme { MobilingAppShell(accessAuthFeatureBridge = auth) } }
    }

    private class FakeAuthActions(
        private val startPayload: AccessAuthSessionPayload = unauthenticatedPayload(),
        private val registerPayload: AccessAuthSessionPayload = unauthenticatedPayload(),
        private val restorePayload: AccessAuthSessionPayload = unauthenticatedPayload(),
        private val confirmPayload: AccessAuthSessionPayload = unauthenticatedPayload(),
        private val startFailure: RuntimeException? = null,
    ) : AccessAuthActions {
        var lastStart: AccessStartAuthRequest? = null
        var lastRegister: AccessRegisterAuthRequest? = null
        var lastVerification: AccessConfirmVerificationRequest? = null
        var logoutCalled = false

        override suspend fun start(request: AccessStartAuthRequest): AccessAuthSessionPayload {
            lastStart = request
            startFailure?.let { throw it }
            return startPayload
        }

        override suspend fun register(request: AccessRegisterAuthRequest): AccessAuthSessionPayload {
            lastRegister = request
            return registerPayload
        }

        override suspend fun restore() = restorePayload
        override suspend fun logout() { logoutCalled = true }
        override suspend fun resendVerification() = verificationPayload()

        override suspend fun confirmVerification(request: AccessConfirmVerificationRequest): AccessAuthSessionPayload {
            lastVerification = request
            return confirmPayload
        }

        override suspend fun challengeSecondFactor() = unauthenticatedPayload()
        override suspend fun verifySecondFactor(request: AccessVerifySecondFactorRequest) = unauthenticatedPayload()
        override suspend fun requestRecovery(request: AccessRequestRecoveryRequest) = unauthenticatedPayload()
        override suspend fun resetRecovery(request: AccessResetRecoveryRequest) = unauthenticatedPayload()
        override suspend fun signInWithPasskey() = unauthenticatedPayload()
        override suspend fun registerPasskey(name: String) = Unit
    }

    companion object {
        private fun authenticatedPayload() = payload("authenticated", true, false)
        private fun verificationPayload() = payload("verification_pending", false, true)
        private fun unauthenticatedPayload() = payload("unauthenticated", false, false)

        private fun payload(status: String, authenticated: Boolean, verification: Boolean) =
            AccessAuthSessionPayload(
                status = status,
                sessionId = if (authenticated) "session-test" else null,
                vendorId = if (authenticated) "vendor-test" else null,
                accessToken = null,
                refreshToken = null,
                expiresAt = if (verification) "2099-01-01T00:00:00Z" else null,
                pendingToken = if (verification) "pending-test" else null,
                authenticated = authenticated,
                requiresVerification = verification,
                requiresSecondFactor = false,
            )
    }
}
