import SwiftUI

public struct MobileDashboardShellView: View {
    private let navigationShellGateway: NavigationShellGateway?
    private let attachmentFeatureBridge: AttachmentFeatureBridge?
    private let catalogFeatureBridge: CatalogFeatureBridge?
    private let cartFeatureBridge: CartFeatureBridge?
    private let pageFeatureBridge: PageFeatureBridge?
    private let vendorId: String?
    private let vendorProfileGateway: VendorProfileGateway?
    private let vendorRuntimeGateway: VendorRuntimeGateway?
    private let vendorSummaryGateway: VendorSummaryGateway?
    private let vendorStatementGateway: VendorStatementGateway?
    private let vendorPayoutGateway: VendorPayoutGateway?
    private let vendorTransactionGateway: VendorTransactionGateway?
    private let onCreatePasskey: () -> Void
    private let onSignOut: () -> Void

    @State private var selectedRoute: String = "dashboard"
    @State private var vendorContentRoute: String = "vendor"
    @State private var moreContentRoute: String = "more"
    @State private var accountOpen: Bool = false
    @State private var shell: MobileNavigationShellScreenContract = MobileDashboardShellView.fallbackShell()

    public init(navigationShellGateway: NavigationShellGateway? = nil, attachmentFeatureBridge: AttachmentFeatureBridge? = nil, catalogFeatureBridge: CatalogFeatureBridge? = nil, cartFeatureBridge: CartFeatureBridge? = nil, pageFeatureBridge: PageFeatureBridge? = nil, vendorId: String? = nil, vendorProfileGateway: VendorProfileGateway? = nil, vendorRuntimeGateway: VendorRuntimeGateway? = nil, vendorSummaryGateway: VendorSummaryGateway? = nil, vendorStatementGateway: VendorStatementGateway? = nil, vendorPayoutGateway: VendorPayoutGateway? = nil, vendorTransactionGateway: VendorTransactionGateway? = nil, onCreatePasskey: @escaping () -> Void, onSignOut: @escaping () -> Void) {
        self.navigationShellGateway = navigationShellGateway
        self.attachmentFeatureBridge = attachmentFeatureBridge
        self.catalogFeatureBridge = catalogFeatureBridge
        self.cartFeatureBridge = cartFeatureBridge
        self.pageFeatureBridge = pageFeatureBridge
        self.vendorId = vendorId
        self.vendorProfileGateway = vendorProfileGateway
        self.vendorRuntimeGateway = vendorRuntimeGateway
        self.vendorSummaryGateway = vendorSummaryGateway
        self.vendorStatementGateway = vendorStatementGateway
        self.vendorPayoutGateway = vendorPayoutGateway
        self.vendorTransactionGateway = vendorTransactionGateway
        self.onCreatePasskey = onCreatePasskey
        self.onSignOut = onSignOut
    }

    public var body: some View {
        TabView(selection: $selectedRoute) {
            NavigationView {
                content(title: "Dashboard", items: shell.bottomPrimary)
                    .toolbar { accountToolbar }
            }
            .tabItem { Label("Dashboard", systemImage: "house") }
            .tag("dashboard")

            NavigationView {
                if vendorContentRoute == "vendor/profile" {
                    MobileVendorProfileView(vendorId: vendorId, vendorProfileGateway: vendorProfileGateway)
                        .toolbar { accountToolbar }
                } else if vendorContentRoute == "vendor/summary" {
                    MobileVendorSummaryView(vendorId: vendorId, vendorSummaryGateway: vendorSummaryGateway)
                        .toolbar { accountToolbar }
                } else if vendorContentRoute == "vendor/runtime" {
                    MobileVendorRuntimeView(vendorId: vendorId, vendorRuntimeGateway: vendorRuntimeGateway)
                        .toolbar { accountToolbar }
                } else if vendorContentRoute == "vendor/statement" {
                    MobileVendorStatementView(vendorId: vendorId, vendorStatementGateway: vendorStatementGateway)
                        .toolbar { accountToolbar }
                } else if vendorContentRoute == "vendor/payout" {
                    MobileVendorPayoutView(vendorId: vendorId, vendorPayoutGateway: vendorPayoutGateway)
                        .toolbar { accountToolbar }
                } else if vendorContentRoute == "vendor/transaction" {
                    MobileVendorTransactionView(vendorId: vendorId, vendorTransactionGateway: vendorTransactionGateway)
                        .toolbar { accountToolbar }
                } else if vendorContentRoute == "attachment" {
                    MobileAttachmentView(vendorId: vendorId, attachmentFeatureBridge: attachmentFeatureBridge)
                        .toolbar { accountToolbar }
                } else {
                    content(title: "Vendor", items: vendorContentRoute == "vendor" ? shell.vendorContext : [])
                        .toolbar { accountToolbar }
                }
            }
            .tabItem { Label("Vendor", systemImage: "storefront") }
            .tag("vendor")

            NavigationView {
                if moreContentRoute == "catalog" {
                    MobileCatalogView(catalogFeatureBridge: catalogFeatureBridge)
                        .toolbar { accountToolbar }
                } else if moreContentRoute == "catalog/browse" || moreContentRoute == "catalog/search" {
                    MobileCatalogView(catalogFeatureBridge: catalogFeatureBridge, searchText: moreContentRoute == "catalog/search" ? "" : nil)
                        .toolbar { accountToolbar }
                } else if moreContentRoute.hasPrefix("catalog/node/") {
                    MobileCatalogView(catalogFeatureBridge: catalogFeatureBridge, catalogNodeId: String(moreContentRoute.dropFirst("catalog/node/".count)))
                        .toolbar { accountToolbar }
                } else if moreContentRoute == "cart" || moreContentRoute == "cart/checkout" {
                    MobileCartView(
                        cartFeatureBridge: cartFeatureBridge,
                        onCheckoutPrepared: { handoffId in
                            moreContentRoute = "cart/checkout/result/\(handoffId)"
                        }
                    )
                    .toolbar { accountToolbar }
                } else if moreContentRoute.hasPrefix("cart/checkout/result/") {
                    MobileCartCheckoutResultView(
                        handoffId: String(moreContentRoute.dropFirst("cart/checkout/result/".count)),
                        onReturnToCart: { moreContentRoute = "cart" }
                    )
                    .toolbar { accountToolbar }
                } else if moreContentRoute == "page" {
                    MobilePageView(pageFeatureBridge: pageFeatureBridge)
                        .toolbar { accountToolbar }
                } else if moreContentRoute.hasPrefix("page/") {
                    MobilePageView(pageFeatureBridge: pageFeatureBridge, slug: String(moreContentRoute.dropFirst("page/".count)).components(separatedBy: "/revision/").first)
                        .toolbar { accountToolbar }
                } else {
                    content(title: "More", items: shell.moreDrawer)
                        .toolbar { accountToolbar }
                }
            }
            .tabItem { Label("More", systemImage: "line.3.horizontal") }
            .tag("more")
        }
        .sheet(isPresented: $accountOpen) {
            NavigationView {
                List {
                    Section("Account") {
                        Button("Create passkey") {
                            accountOpen = false
                            onCreatePasskey()
                        }
                        ForEach(shell.accountQuick.filter { $0.visible }) { item in
                            row(item)
                                .onTapGesture { handle(item) }
                        }
                    }
                }
                .navigationTitle("Account")
                .navigationBarTitleDisplayMode(.inline)
            }
            
        }
        .task {
            guard let navigationShellGateway else {
                return
            }

            do {
                shell = MobileNavigationShellScreenContract(
                    payload: try await LoadNavigationShellUseCase(gateway: navigationShellGateway)()
                )
            } catch {
                shell = MobileDashboardShellView.fallbackShell()
            }
        }
    }

    @ToolbarContentBuilder
    private var accountToolbar: some ToolbarContent {
        ToolbarItem(placement: .navigationBarTrailing) {
            Button("Account") { accountOpen = true }
        }
    }

    private func content(title: String, items: [MobileNavigationItemPayload]) -> some View {
        List {
            Section {
                Text("Root shell is loaded from Navigating publication. Inactive modules stay visible as Coming soon.")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }

            Section(title) {
                ForEach(items.filter { $0.visible }) { item in
                    row(item)
                        .onTapGesture { handle(item) }
                }
            }
        }
        .navigationTitle(title)
    }

    private func row(_ item: MobileNavigationItemPayload) -> some View {
        HStack(spacing: 12) {
            Image(systemName: systemImage(for: item))
                .foregroundColor(item.enabled ? .blue : .secondary)
                .frame(width: 24)

            VStack(alignment: .leading, spacing: 2) {
                Text(item.label)
                Text(item.badge ?? item.route ?? item.key)
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }

            Spacer()

            if !item.enabled {
                Text("Coming soon")
                    .font(.caption2)
                    .foregroundStyle(.secondary)
                    .padding(.horizontal, 8)
                    .padding(.vertical, 4)
                    .background(.quaternary, in: Capsule())
            }
        }
        .opacity(item.enabled ? 1.0 : 0.55)
    }

    private func handle(_ item: MobileNavigationItemPayload) {
        if MobileRouteResolver.isSignOutAction(action: item.action, route: item.route) {
            onSignOut()
            return
        }

        guard item.enabled, let route = item.route else {
            return
        }

        guard isHandledRoute(route) else {
            return
        }

        if route == "attachment" {
            vendorContentRoute = "attachment"
            selectedRoute = "vendor"
            accountOpen = false
            return
        }

        if route.hasPrefix("vendor/") {
            vendorContentRoute = route
            selectedRoute = "vendor"
            accountOpen = false
            return
        }

        if route == "vendor" {
            vendorContentRoute = "vendor"
        }

        if route.hasPrefix("catalog") || route.hasPrefix("page") || route == "cart" {
            moreContentRoute = route
            selectedRoute = "more"
            accountOpen = false
            return
        }

        moreContentRoute = "more"
        selectedRoute = route
        accountOpen = false
    }

    private func systemImage(for item: MobileNavigationItemPayload) -> String {
        switch item.icon {
        case "store": return "storefront"
        case "person": return "person.crop.circle"
        case "attachment": return "paperclip"
        case "message": return "message"
        case "catalog": return "bag"
        case "cart": return "cart"
        case "page": return "doc.text"
        case "key": return "key"
        case "logout": return "rectangle.portrait.and.arrow.right"
        case "menu": return "line.3.horizontal"
        case "summary": return "chart.bar"
        case "statement": return "doc.text"
        case "payout": return "dollarsign.circle"
        case "receipt": return "list.bullet.rectangle"
        default: return "house"
        }
    }

    private func isHandledRoute(_ route: String) -> Bool {
        MobileRouteResolver.isCurrentlyRenderable(route)
    }

    private static func fallbackShell() -> MobileNavigationShellScreenContract {
        MobileNavigationShellScreenContract(
            bottomPrimary: [
                item("dashboard", "Dashboard", "dashboard", true, "dashboard"),
                item("vendor", "Vendor", "store", true, "vendor"),
                item("more", "More", "menu", true, "more"),
            ],
            accountQuick: [
                item("vendor_profile", "My Profile", "person", true, "vendor/profile"),
                item("access_password", "Change Password", "key", false, "access/password"),
                item("access_verification", "Verification", "key", false, "access/verification"),
                item("vendor_attachment", "My Attachment", "attachment", true, "attachment"),
                item("access_sign_out", "Sign Out", "logout", true, "access/sign-out", action: "access.sign_out"),
            ],
            moreDrawer: [
                item("dashboard", "Dashboard", "dashboard", true, "dashboard"),
                item("vendor", "Vendor", "store", true, "vendor"),
                item("catalog", "Catalog", "catalog", false, "catalog"),
                item("cart", "Cart", "cart", false, "cart"),
                item("page", "Pages", "page", true, "page"),
                item("message", "Message", "message", false, "message"),
                item("attachment", "Attachment", "attachment", true, "attachment"),
            ],
            vendorContext: [
                item("vendor_overview", "My Vendor", "store", true, "vendor"),
                item("vendor_profile", "My Profile", "person", true, "vendor/profile"),
                item("vendor_summary", "Summary", "summary", true, "vendor/summary"),
                item("vendor_runtime", "Runtime", "summary", true, "vendor/runtime"),
                item("vendor_statement", "Statement", "statement", true, "vendor/statement"),
                item("vendor_payout", "Payout", "payout", true, "vendor/payout"),
                item("vendor_transaction", "Transaction", "receipt", true, "vendor/transaction"),
                item("vendor_attachment", "My Attachment", "attachment", true, "attachment"),
            ]
        )
    }

    private static func item(_ key: String, _ label: String, _ icon: String, _ enabled: Bool, _ route: String, action: String? = nil) -> MobileNavigationItemPayload {
        MobileNavigationItemPayload(
            id: key,
            key: key,
            label: label,
            icon: icon,
            badge: enabled ? nil : "Coming soon",
            enabled: enabled,
            visible: true,
            status: enabled ? "active" : "coming_soon",
            disabledReason: enabled ? nil : "component_disabled",
            requiredComponent: nil,
            location: "mobile",
            group: "fallback",
            groupLabel: "Fallback",
            action: action,
            route: route
        )
    }
}




