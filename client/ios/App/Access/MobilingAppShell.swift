import SwiftUI

public struct MobilingAppShell: View {
    @State private var currentScreen: AccessScreen = .welcome
    @State private var activeVendorId: String?
    private let authFeatureBridge: AuthFeatureBridge?
    private let attachmentFeatureBridge: AttachmentFeatureBridge?
    private let catalogFeatureBridge: CatalogFeatureBridge?
    private let cartFeatureBridge: CartFeatureBridge?
    private let pageFeatureBridge: PageFeatureBridge?
    private let navigationShellGateway: NavigationShellGateway?
    private let vendorProfileGateway: VendorProfileGateway?
    private let vendorRuntimeGateway: VendorRuntimeGateway?
    private let vendorSummaryGateway: VendorSummaryGateway?
    private let vendorStatementGateway: VendorStatementGateway?
    private let vendorPayoutGateway: VendorPayoutGateway?
    private let vendorTransactionGateway: VendorTransactionGateway?

    public init(authFeatureBridge: AuthFeatureBridge? = nil, attachmentFeatureBridge: AttachmentFeatureBridge? = nil, catalogFeatureBridge: CatalogFeatureBridge? = nil, cartFeatureBridge: CartFeatureBridge? = nil, pageFeatureBridge: PageFeatureBridge? = nil, navigationShellGateway: NavigationShellGateway? = nil, vendorProfileGateway: VendorProfileGateway? = nil, vendorRuntimeGateway: VendorRuntimeGateway? = nil, vendorSummaryGateway: VendorSummaryGateway? = nil, vendorStatementGateway: VendorStatementGateway? = nil, vendorPayoutGateway: VendorPayoutGateway? = nil, vendorTransactionGateway: VendorTransactionGateway? = nil) {
        self.authFeatureBridge = authFeatureBridge
        self.attachmentFeatureBridge = attachmentFeatureBridge
        self.catalogFeatureBridge = catalogFeatureBridge
        self.cartFeatureBridge = cartFeatureBridge
        self.pageFeatureBridge = pageFeatureBridge
        self.navigationShellGateway = navigationShellGateway
        self.vendorProfileGateway = vendorProfileGateway
        self.vendorRuntimeGateway = vendorRuntimeGateway
        self.vendorSummaryGateway = vendorSummaryGateway
        self.vendorStatementGateway = vendorStatementGateway
        self.vendorPayoutGateway = vendorPayoutGateway
        self.vendorTransactionGateway = vendorTransactionGateway
    }

    public var body: some View {
        Group {
            switch currentScreen {
            case .dashboard:
                MobileDashboardShellView(
                    navigationShellGateway: navigationShellGateway,
                    attachmentFeatureBridge: attachmentFeatureBridge,
                    catalogFeatureBridge: catalogFeatureBridge,
                    cartFeatureBridge: cartFeatureBridge,
                    pageFeatureBridge: pageFeatureBridge,
                    vendorId: activeVendorId,
                    vendorProfileGateway: vendorProfileGateway,
                    vendorRuntimeGateway: vendorRuntimeGateway,
                    vendorSummaryGateway: vendorSummaryGateway,
                    vendorStatementGateway: vendorStatementGateway,
                    vendorPayoutGateway: vendorPayoutGateway,
                    vendorTransactionGateway: vendorTransactionGateway,
                    onCreatePasskey: {
                        Task {
                            try? await authFeatureBridge?.registerPasskey(name: "iPhone passkey")
                        }
                    },
                    onSignOut: { clearAccessSession() }
                )
            case .welcome:
                AccessWelcomeView(
                    onSignIn: { currentScreen = .signIn },
                    onCreateAccess: { currentScreen = .register }
                )
            case .signIn:
                SignInView(
                    onBack: { currentScreen = .welcome },
                    onCreateAccess: { currentScreen = .register },
                    onRecoverAccess: { currentScreen = .recoveryRequest },
                    onStartAccess: { request in
                        guard let authFeatureBridge else {
                            return nil
                        }
                        return try await authFeatureBridge.start(request: request)
                    },
                    onPasskeySignIn: {
                        guard let authFeatureBridge else { return nil }
                        return try await authFeatureBridge.signInWithPasskey()
                    },
                    onAccessSession: { payload in applyAccessSession(payload) }
                )
            case .register:
                RegisterAccessView(
                    onBack: { currentScreen = .welcome },
                    onSignIn: { currentScreen = .signIn },
                    onRegisterAccess: { request in
                        guard let authFeatureBridge else {
                            return nil
                        }
                        return try await authFeatureBridge.register(request: request)
                    },
                    onAccessSession: { payload in applyAccessSession(payload) }
                )
            case .verificationRequired:
                VerificationRequiredView(
                    onUseDifferentAccess: { clearAccessSession() },
                    onConfirmVerification: { request in
                        guard let authFeatureBridge else { return nil }
                        return try await authFeatureBridge.confirmVerification(request: request)
                    },
                    onResendVerification: {
                        guard let authFeatureBridge else { return nil }
                        return try await authFeatureBridge.resendVerification()
                    },
                    onAccessSession: { payload in applyAccessSession(payload) }
                )
            case .secondFactorRequired:
                SecondFactorRequiredView(
                    onUseDifferentAccess: { clearAccessSession() },
                    onChallengeSecondFactor: {
                        guard let authFeatureBridge else { return nil }
                        return try await authFeatureBridge.challengeSecondFactor()
                    },
                    onVerifySecondFactor: { request in
                        guard let authFeatureBridge else { return nil }
                        return try await authFeatureBridge.verifySecondFactor(request: request)
                    },
                    onAccessSession: { payload in applyAccessSession(payload) }
                )
            case .recoveryRequest:
                RecoveryRequestView(
                    onBack: { currentScreen = .signIn },
                    onHaveRecoveryCode: { currentScreen = .recoveryReset },
                    onRequestRecovery: { request in
                        guard let authFeatureBridge else {
                            return nil
                        }
                        return try await authFeatureBridge.requestRecovery(request: request)
                    },
                    onAccessSession: { payload in applyAccessSession(payload) }
                )
            case .recoveryReset:
                RecoveryResetView(
                    onBack: { currentScreen = .recoveryRequest },
                    onRequestRecovery: { currentScreen = .recoveryRequest },
                    onResetRecovery: { request in
                        guard let authFeatureBridge else {
                            return nil
                        }
                        return try await authFeatureBridge.resetRecovery(request: request)
                    },
                    onAccessSession: { payload in applyAccessSession(payload) }
                )
            }
        }
        .task {
            guard let authFeatureBridge else {
                return
            }

            do {
                applyAccessSession(try await authFeatureBridge.restore())
            } catch {
            }
        }
    }

    private func applyAccessSession(_ payload: AuthSessionPayload) {
        activeVendorId = payload.vendorId
        currentScreen = payload.toAccessScreen()
    }

    private func clearAccessSession() {
        Task {
            do {
                try await authFeatureBridge?.logout()
            } catch {
            }

            activeVendorId = nil
            currentScreen = .welcome
        }
    }
}

