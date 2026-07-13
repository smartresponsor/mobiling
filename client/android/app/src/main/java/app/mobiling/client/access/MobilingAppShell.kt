package app.mobiling.client.access

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.mobiling.client.attachment.AttachmentFeatureBridge
import app.mobiling.client.auth.AccessAuthFeatureBridge
import app.mobiling.client.catalog.CatalogFeatureBridge
import app.mobiling.client.contract.auth.session.AccessAuthSessionPayload
import app.mobiling.client.cart.CartFeatureBridge
import app.mobiling.client.dashboard.DashboardMobileShell
import app.mobiling.client.page.PageFeatureBridge
import app.mobiling.client.data.navigation.shell.NavigationShellGateway
import app.mobiling.client.data.vendor.payout.VendorPayoutGateway
import app.mobiling.client.data.vendor.profile.VendorProfileGateway
import app.mobiling.client.data.vendor.runtime.VendorRuntimeGateway
import app.mobiling.client.data.vendor.statement.VendorStatementGateway
import app.mobiling.client.data.vendor.summary.VendorSummaryGateway
import app.mobiling.client.data.vendor.transaction.VendorTransactionGateway
import kotlinx.coroutines.launch

@Composable
fun MobilingAppShell(
    accessAuthFeatureBridge: AccessAuthFeatureBridge? = null,
    cartFeatureBridge: CartFeatureBridge? = null,
    catalogFeatureBridge: CatalogFeatureBridge? = null,
    attachmentFeatureBridge: AttachmentFeatureBridge? = null,
    pageFeatureBridge: PageFeatureBridge? = null,
    navigationShellGateway: NavigationShellGateway? = null,
    vendorProfileGateway: VendorProfileGateway? = null,
    vendorRuntimeGateway: VendorRuntimeGateway? = null,
    vendorSummaryGateway: VendorSummaryGateway? = null,
    vendorStatementGateway: VendorStatementGateway? = null,
    vendorPayoutGateway: VendorPayoutGateway? = null,
    vendorTransactionGateway: VendorTransactionGateway? = null,
) {
    var currentScreen by rememberSaveable { mutableStateOf(AccessScreen.Welcome) }
    var activeVendorId by rememberSaveable { mutableStateOf<String?>(null) }
    val coroutineScope = rememberCoroutineScope()

    fun applyAccessSession(payload: AccessAuthSessionPayload) {
        activeVendorId = payload.vendorId
        currentScreen = payload.toAccessScreen()
    }

    fun clearAccessSession() {
        coroutineScope.launch {
            try {
                accessAuthFeatureBridge?.logout()
            } catch (_: Exception) {
            }

            activeVendorId = null
            currentScreen = AccessScreen.Welcome
        }
    }

    LaunchedEffect(accessAuthFeatureBridge) {
        val payload = try {
            accessAuthFeatureBridge?.restore()
        } catch (_: Exception) {
            null
        }

        if (payload != null) {
            applyAccessSession(payload)
        }
    }

    Surface(Modifier.fillMaxSize()) {
        when (currentScreen) {
            AccessScreen.Dashboard -> DashboardMobileShell(
                navigationShellGateway = navigationShellGateway,
                cartFeatureBridge = cartFeatureBridge,
                catalogFeatureBridge = catalogFeatureBridge,
                attachmentFeatureBridge = attachmentFeatureBridge,
                pageFeatureBridge = pageFeatureBridge,
                vendorId = activeVendorId,
                vendorProfileGateway = vendorProfileGateway,
                vendorRuntimeGateway = vendorRuntimeGateway,
                vendorSummaryGateway = vendorSummaryGateway,
                vendorStatementGateway = vendorStatementGateway,
                vendorPayoutGateway = vendorPayoutGateway,
                vendorTransactionGateway = vendorTransactionGateway,
                onCreatePasskey = {
                    coroutineScope.launch {
                        try {
                            accessAuthFeatureBridge?.registerPasskey("Android passkey")
                        } catch (_: Exception) {
                        }
                    }
                },
                onSignOut = { clearAccessSession() },
            )

            AccessScreen.Welcome -> AccessWelcomeScreen(
                onSignIn = { currentScreen = AccessScreen.SignIn },
                onCreateAccess = { currentScreen = AccessScreen.Register },
            )

            AccessScreen.SignIn -> SignInScreen(
                onBack = { currentScreen = AccessScreen.Welcome },
                onCreateAccess = { currentScreen = AccessScreen.Register },
                onRecoverAccess = { currentScreen = AccessScreen.RecoveryRequest },
                onStartAccess = { request -> accessAuthFeatureBridge?.start(request) },
                onPasskeySignIn = { accessAuthFeatureBridge?.signInWithPasskey() },
                onAccessSession = { payload -> applyAccessSession(payload) },
            )

            AccessScreen.Register -> RegisterAccessScreen(
                onBack = { currentScreen = AccessScreen.Welcome },
                onSignIn = { currentScreen = AccessScreen.SignIn },
                onRegisterAccess = { request -> accessAuthFeatureBridge?.register(request) },
                onAccessSession = { payload -> applyAccessSession(payload) },
            )

            AccessScreen.VerificationRequired -> VerificationRequiredScreen(
                onUseDifferentAccess = { clearAccessSession() },
                onConfirmVerification = { request -> accessAuthFeatureBridge?.confirmVerification(request) },
                onResendVerification = { accessAuthFeatureBridge?.resendVerification() },
                onAccessSession = { payload -> applyAccessSession(payload) },
            )

            AccessScreen.SecondFactorRequired -> SecondFactorRequiredScreen(
                onUseDifferentAccess = { clearAccessSession() },
                onChallengeSecondFactor = { accessAuthFeatureBridge?.challengeSecondFactor() },
                onVerifySecondFactor = { request -> accessAuthFeatureBridge?.verifySecondFactor(request) },
                onAccessSession = { payload -> applyAccessSession(payload) },
            )

            AccessScreen.RecoveryRequest -> RecoveryRequestScreen(
                onBack = { currentScreen = AccessScreen.SignIn },
                onHaveRecoveryCode = { currentScreen = AccessScreen.RecoveryReset },
                onRequestRecovery = { request -> accessAuthFeatureBridge?.requestRecovery(request) },
                onAccessSession = { payload -> applyAccessSession(payload) },
            )

            AccessScreen.RecoveryReset -> RecoveryResetScreen(
                onBack = { currentScreen = AccessScreen.RecoveryRequest },
                onRequestRecovery = { currentScreen = AccessScreen.RecoveryRequest },
                onResetRecovery = { request -> accessAuthFeatureBridge?.resetRecovery(request) },
                onAccessSession = { payload -> applyAccessSession(payload) },
            )
        }
    }
}

