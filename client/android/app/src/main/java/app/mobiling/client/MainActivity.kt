package app.mobiling.client

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import app.mobiling.client.access.MobilingAppShell
import app.mobiling.client.attachment.AttachmentFeatureBridge
import app.mobiling.client.auth.AccessAuthFeatureBridge
import app.mobiling.client.auth.AndroidPasskeyCoordinator
import app.mobiling.client.catalog.CatalogFeatureBridge
import app.mobiling.client.cart.CartFeatureBridge
import app.mobiling.client.data.attachment.AttachmentHttpGateway
import app.mobiling.client.data.auth.session.AccessHttpAuthSessionGateway
import app.mobiling.client.data.auth.session.AccessSecureTokenStore
import app.mobiling.client.data.catalog.CatalogHttpGateway
import app.mobiling.client.data.cart.CartHttpGateway
import app.mobiling.client.data.cart.DataStoreCartTokenStore
import app.mobiling.client.data.navigation.shell.NavigationHttpShellGateway
import app.mobiling.client.data.page.HttpPageGateway
import app.mobiling.client.data.vendor.payout.VendorHttpPayoutGateway
import app.mobiling.client.data.vendor.profile.VendorHttpProfileGateway
import app.mobiling.client.data.vendor.runtime.VendorHttpRuntimeGateway
import app.mobiling.client.data.vendor.statement.VendorHttpStatementGateway
import app.mobiling.client.data.vendor.summary.VendorHttpSummaryGateway
import app.mobiling.client.data.vendor.transaction.VendorHttpTransactionGateway
import app.mobiling.client.page.PageFeatureBridge

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val accessGateway = AccessHttpAuthSessionGateway(
            baseUrl = MobileClientRuntimeConfig.mobileEdgeBaseUrl,
            tokenStore = AccessSecureTokenStore(applicationContext),
        )
        val accessAuthFeatureBridge = AccessAuthFeatureBridge(
            gateway = accessGateway,
            passkeyCoordinator = AndroidPasskeyCoordinator(this, accessGateway),
        )
        val cartGateway = CartHttpGateway(
            baseUrl = MobileClientRuntimeConfig.mobileEdgeBaseUrl,
            tokenStore = DataStoreCartTokenStore(applicationContext),
        )
        val cartFeatureBridge = CartFeatureBridge(
            reader = cartGateway,
            writer = cartGateway,
            checkoutGateway = cartGateway,
        )
        val attachmentGateway = AttachmentHttpGateway(baseUrl = MobileClientRuntimeConfig.mobileEdgeBaseUrl)
        val attachmentFeatureBridge = AttachmentFeatureBridge(
            reader = attachmentGateway,
            writer = attachmentGateway,
        )
        val catalogGateway = CatalogHttpGateway(baseUrl = MobileClientRuntimeConfig.mobileEdgeBaseUrl)
        val catalogFeatureBridge = CatalogFeatureBridge(
            browseGateway = catalogGateway,
            detailGateway = catalogGateway,
        )
        val pageFeatureBridge = PageFeatureBridge(
            pageGateway = HttpPageGateway(baseUrl = MobileClientRuntimeConfig.mobileEdgeBaseUrl),
        )

        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    MobilingAppShell(
                        accessAuthFeatureBridge = accessAuthFeatureBridge,
                        cartFeatureBridge = cartFeatureBridge,
                        catalogFeatureBridge = catalogFeatureBridge,
                        attachmentFeatureBridge = attachmentFeatureBridge,
                        pageFeatureBridge = pageFeatureBridge,
                        navigationShellGateway = NavigationHttpShellGateway(baseUrl = MobileClientRuntimeConfig.mobileEdgeBaseUrl),
                        vendorProfileGateway = VendorHttpProfileGateway(baseUrl = MobileClientRuntimeConfig.mobileEdgeBaseUrl),
                        vendorRuntimeGateway = VendorHttpRuntimeGateway(baseUrl = MobileClientRuntimeConfig.mobileEdgeBaseUrl),
                        vendorSummaryGateway = VendorHttpSummaryGateway(baseUrl = MobileClientRuntimeConfig.mobileEdgeBaseUrl),
                        vendorStatementGateway = VendorHttpStatementGateway(baseUrl = MobileClientRuntimeConfig.mobileEdgeBaseUrl),
                        vendorPayoutGateway = VendorHttpPayoutGateway(baseUrl = MobileClientRuntimeConfig.mobileEdgeBaseUrl),
                        vendorTransactionGateway = VendorHttpTransactionGateway(baseUrl = MobileClientRuntimeConfig.mobileEdgeBaseUrl),
                    )
                }
            }
        }
    }
}


