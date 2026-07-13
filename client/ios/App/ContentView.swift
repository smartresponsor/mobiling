import SwiftUI
import MobileClient

struct ContentView: View {
    private let cartGateway = HttpCartGateway(baseUrl: MobileClientRuntimeConfig.mobileEdgeBaseUrl)

    var body: some View {
        MobilingAppShell(
            authFeatureBridge: makeAuthFeatureBridge(),
            attachmentFeatureBridge: AttachmentFeatureBridge(
                reader: HttpAttachmentGateway(baseUrl: MobileClientRuntimeConfig.mobileEdgeBaseUrl),
                writer: HttpAttachmentGateway(baseUrl: MobileClientRuntimeConfig.mobileEdgeBaseUrl)
            ),
            catalogFeatureBridge: CatalogFeatureBridge(
                browseGateway: HttpCatalogGateway(baseUrl: MobileClientRuntimeConfig.mobileEdgeBaseUrl),
                detailGateway: HttpCatalogGateway(baseUrl: MobileClientRuntimeConfig.mobileEdgeBaseUrl)
            ),
            cartFeatureBridge: CartFeatureBridge(
                reader: cartGateway,
                writer: cartGateway,
                checkoutGateway: cartGateway
            ),
            pageFeatureBridge: PageFeatureBridge(
                gateway: HttpPageGateway(baseUrl: MobileClientRuntimeConfig.mobileEdgeBaseUrl)
            ),
            navigationShellGateway: HttpNavigationShellGateway(baseUrl: MobileClientRuntimeConfig.mobileEdgeBaseUrl),
            vendorProfileGateway: HttpVendorProfileGateway(baseUrl: MobileClientRuntimeConfig.mobileEdgeBaseUrl),
            vendorRuntimeGateway: HttpVendorRuntimeGateway(baseUrl: MobileClientRuntimeConfig.mobileEdgeBaseUrl),
            vendorSummaryGateway: HttpVendorSummaryGateway(baseUrl: MobileClientRuntimeConfig.mobileEdgeBaseUrl),
            vendorStatementGateway: HttpVendorStatementGateway(baseUrl: MobileClientRuntimeConfig.mobileEdgeBaseUrl),
            vendorPayoutGateway: HttpVendorPayoutGateway(baseUrl: MobileClientRuntimeConfig.mobileEdgeBaseUrl),
            vendorTransactionGateway: HttpVendorTransactionGateway(baseUrl: MobileClientRuntimeConfig.mobileEdgeBaseUrl)
        )
    }

    @MainActor
    private func makeAuthFeatureBridge() -> AuthFeatureBridge {
        let gateway = HttpAuthSessionGateway(
            baseUrl: MobileClientRuntimeConfig.mobileEdgeBaseUrl,
            tokenStore: KeychainAccessTokenStore()
        )

        return AuthFeatureBridge(
            gateway: gateway,
            passkeyCoordinator: ApplePasskeyCoordinator(gateway: gateway)
        )
    }
}


