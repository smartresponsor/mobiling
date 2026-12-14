package app.mobiling.client

import android.content.Context
import app.mobiling.client.data.auth.session.*
import app.mobiling.client.auth.AndroidPasskeyCoordinator
import app.mobiling.client.data.page.HttpPageGateway
import app.mobiling.client.page.PageFeatureBridge
import app.mobiling.client.data.vendor.runtime.VendorHttpRuntimeGateway
import app.mobiling.client.attachment.AttachmentFeatureBridge
import app.mobiling.client.auth.AccessAuthFeatureBridge
import app.mobiling.client.cart.AndroidCartTokenStore
import app.mobiling.client.cart.CartFeatureBridge
import app.mobiling.client.catalog.CatalogFeatureBridge
import app.mobiling.client.data.attachment.AttachmentHttpGateway
import app.mobiling.client.data.auth.session.AccessHttpAuthSessionGateway
import app.mobiling.client.data.cart.CartHttpGateway
import app.mobiling.client.data.cart.CartTokenStore
import app.mobiling.client.data.cart.InMemoryCartTokenStore
import app.mobiling.client.data.catalog.CatalogHttpGateway
import app.mobiling.client.data.currency.CurrencyHttpGateway
import app.mobiling.client.data.navigation.shell.NavigationHttpShellGateway
import app.mobiling.client.data.message.thread.MessageHttpThreadGateway
import app.mobiling.client.data.notification.NotificationHttpGateway
import app.mobiling.client.data.order.OrderHttpGateway
import app.mobiling.client.data.product.ProductHttpGateway
import app.mobiling.client.data.project.ProjectHttpGateway
import app.mobiling.client.data.support.SupportHttpGateway
import app.mobiling.client.data.retail.placement.RetailPlacementHttpGateway
import app.mobiling.client.data.vendor.payout.VendorHttpPayoutGateway
import app.mobiling.client.data.vendor.profile.VendorHttpProfileGateway
import app.mobiling.client.data.vendor.statement.VendorHttpStatementGateway
import app.mobiling.client.data.vendor.summary.VendorHttpSummaryGateway
import app.mobiling.client.data.vendor.transaction.VendorHttpTransactionGateway
import app.mobiling.client.data.wallet.WalletHttpGateway
import app.mobiling.client.message.MessageFeatureBridge
import app.mobiling.client.notification.NotificationFeatureBridge
import app.mobiling.client.support.SupportFeatureBridge
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient

class MobileApplicationGraph private constructor(
    val composition: MobileApplicationComposition,
    private val cartTokenStore: CartTokenStore,
    context: Context? = null,
) {
    private val baseUrl = composition.mobileEdgeBaseUrl
    private val sessionCookies = mutableListOf<Cookie>()
    private val httpClient = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("X-Application-Key", composition.configuration.product.code)
                .header("X-Application-Environment", composition.configuration.environment.code)
                .build()
            chain.proceed(request)
        }
        .cookieJar(object : CookieJar {
            @Synchronized
            override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
                val now = System.currentTimeMillis()
                sessionCookies.removeAll { existing ->
                    existing.expiresAt <= now || cookies.any { incoming ->
                        existing.name == incoming.name &&
                            existing.domain == incoming.domain &&
                            existing.path == incoming.path
                    }
                }
                sessionCookies += cookies.filter { cookie -> cookie.expiresAt > now }
            }

            @Synchronized
            override fun loadForRequest(url: HttpUrl): List<Cookie> {
                val now = System.currentTimeMillis()
                sessionCookies.removeAll { cookie -> cookie.expiresAt <= now }
                return sessionCookies.filter { cookie -> cookie.matches(url) }
            }
        })
        .build()
    private val cartGateway = CartHttpGateway(baseUrl, httpClient, cartTokenStore)
    private val attachmentGateway = AttachmentHttpGateway(baseUrl, httpClient)
    private val catalogGateway = CatalogHttpGateway(
        baseUrl,
        composition.configuration.catalog.primaryCatalog,
        httpClient,
    )

    private val accessStore = context?.let { AccessSecureTokenStore(it.applicationContext) } ?: object : AccessTokenStore {
        private var state = AccessStoredTokenState(null, null, null, null, null)
        override fun read() = state
        override fun write(state: AccessStoredTokenState) { this.state = state }
        override fun clear() { state = AccessStoredTokenState(null, null, null, null, null) }
    }
    private val accessGateway = AccessHttpAuthSessionGateway(baseUrl, accessStore, httpClient)
    val accessAuthFeatureBridge = AccessAuthFeatureBridge(accessGateway, context?.let { AndroidPasskeyCoordinator(it, accessGateway) })
    val pageFeatureBridge = PageFeatureBridge(HttpPageGateway(baseUrl, httpClient))
    val vendorRuntimeGateway = VendorHttpRuntimeGateway(baseUrl, httpClient)
    val cartFeatureBridge = CartFeatureBridge(cartGateway, cartGateway, cartGateway)
    val attachmentFeatureBridge = AttachmentFeatureBridge(attachmentGateway, attachmentGateway)
    val catalogFeatureBridge = CatalogFeatureBridge(catalogGateway, catalogGateway)
    val currencyGateway = CurrencyHttpGateway(baseUrl, httpClient)
    val navigationShellGateway = NavigationHttpShellGateway(baseUrl, httpClient)
    val messageFeatureBridge = MessageFeatureBridge(MessageHttpThreadGateway(baseUrl, httpClient))
    val notificationFeatureBridge = NotificationFeatureBridge(NotificationHttpGateway(baseUrl, httpClient))
    val supportFeatureBridge = SupportFeatureBridge(SupportHttpGateway(baseUrl, httpClient))
    val productGateway = ProductHttpGateway(baseUrl, httpClient)
    val retailPlacementGateway = RetailPlacementHttpGateway(baseUrl, httpClient)
    val orderGateway = OrderHttpGateway(baseUrl, httpClient)
    val projectGateway = ProjectHttpGateway(baseUrl, httpClient)
    val vendorProfileGateway = VendorHttpProfileGateway(baseUrl, httpClient)
    val vendorSummaryGateway = VendorHttpSummaryGateway(baseUrl, httpClient)
    val vendorStatementGateway = VendorHttpStatementGateway(baseUrl, httpClient)
    val vendorPayoutGateway = VendorHttpPayoutGateway(baseUrl, httpClient)
    val vendorTransactionGateway = VendorHttpTransactionGateway(baseUrl, httpClient)
    val walletGateway = WalletHttpGateway(baseUrl, httpClient)

    companion object {
        fun current(composition: MobileApplicationComposition = MobileApplicationComposer.current()) =
            MobileApplicationGraph(composition, InMemoryCartTokenStore())

        fun current(context: Context, composition: MobileApplicationComposition = MobileApplicationComposer.current()) =
            MobileApplicationGraph(composition, AndroidCartTokenStore(context.applicationContext), context)

        fun current(localText: Map<String, String>): MobileApplicationGraph =
            MobileApplicationGraph(MobileApplicationComposer.current(localText), InMemoryCartTokenStore())

        fun current(context: Context, localText: Map<String, String>): MobileApplicationGraph =
            MobileApplicationGraph(MobileApplicationComposer.current(localText), AndroidCartTokenStore(context.applicationContext), context)
    }
}
