import SwiftUI

public struct MobileCartView: View {
    private let cartFeatureBridge: CartFeatureBridge?
    private let onCheckoutPrepared: (String) -> Void

    @State private var cart: CartPayload?
    @State private var errorText: String?
    @State private var gatewayError: HttpCartGatewayError?
    @State private var checkoutText: String?
    @State private var isBusy = false

    public init(
        cartFeatureBridge: CartFeatureBridge?,
        onCheckoutPrepared: @escaping (String) -> Void = { _ in }
    ) {
        self.cartFeatureBridge = cartFeatureBridge
        self.onCheckoutPrepared = onCheckoutPrepared
    }

    public var body: some View {
        List {
            Section {
                Text(statusText)
                    .font(.footnote)
                    .foregroundColor(errorText == nil ? Color.secondary : Color.red)
                if gatewayError?.isConflict == true || gatewayError?.isUnavailable == true {
                    Button(gatewayError?.isConflict == true ? "Reload latest cart" : "Retry cart") {
                        load()
                    }
                    .disabled(isBusy)
                }
            }

            Section("Items") {
                if isBusy && cart == nil {
                    ProgressView()
                } else if cart?.items.isEmpty != false {
                    Text("Your cart is empty.")
                        .foregroundStyle(.secondary)
                } else {
                    ForEach(cart?.items ?? []) { item in
                        VStack(alignment: .leading, spacing: 8) {
                            HStack {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(item.title)
                                    Text("\(item.quantity) × \(money(item.unitPriceMinor, item.currencyCode))")
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                }
                                Spacer()
                                Text(money(item.lineTotalMinor, item.currencyCode))
                            }

                            HStack {
                                Button("−") {
                                    guard item.quantity > 1 else { return }
                                    mutate {
                                        try await cartFeatureBridge?.update(
                                            CartUpdateItemQuantityRequest(
                                                itemId: item.itemId,
                                                quantity: item.quantity - 1
                                            )
                                        )
                                    }
                                }
                                .disabled(isBusy || item.quantity <= 1)

                                Button("+") {
                                    mutate {
                                        try await cartFeatureBridge?.update(
                                            CartUpdateItemQuantityRequest(
                                                itemId: item.itemId,
                                                quantity: item.quantity + 1
                                            )
                                        )
                                    }
                                }
                                .disabled(isBusy)

                                Button("Remove", role: .destructive) {
                                    mutate {
                                        try await cartFeatureBridge?.omit(itemId: item.itemId)
                                    }
                                }
                                .disabled(isBusy)
                            }
                        }
                    }
                }
            }

            Section("Summary") {
                Text("Total: \(money(cart?.totalMinor ?? 0, cart?.currencyCode ?? "USD"))")

                HStack {
                    Button("Refresh") {
                        load()
                    }
                    .disabled(isBusy)

                    Button("Checkout") {
                        prepareCheckout()
                    }
                    .disabled(isBusy || cart?.items.isEmpty != false)
                }
            }
        }
        .navigationTitle("Cart")
        .task {
            await loadCart()
        }
    }

    private var statusText: String {
        if let errorText { return errorText }
        if let checkoutText { return checkoutText }
        if isBusy { return "Working…" }
        return "Current cart status: \(cart?.status ?? "not loaded")"
    }

    private func load() {
        Task { await loadCart() }
    }

    private func loadCart() async {
        guard let cartFeatureBridge else {
            errorText = "Cart bridge is not configured."
            return
        }

        isBusy = true
        do {
            cart = try await cartFeatureBridge.current()
            errorText = nil
            gatewayError = nil
        } catch {
            gatewayError = error as? HttpCartGatewayError
            errorText = cartErrorText(error)
        }
        isBusy = false
    }

    private func mutate(_ operation: @escaping () async throws -> CartPayload?) {
        guard isBusy == false else { return }

        Task {
            isBusy = true
            do {
                if let payload = try await operation() {
                    cart = payload
                }
                errorText = nil
                gatewayError = nil
                checkoutText = nil
            } catch {
                gatewayError = error as? HttpCartGatewayError
                errorText = cartErrorText(error)
            }
            isBusy = false
        }
    }

    private func prepareCheckout() {
        guard let cartFeatureBridge, isBusy == false else { return }

        Task {
            isBusy = true
            do {
                let handoff = try await cartFeatureBridge.checkoutHandoff()
                checkoutText = "Checkout \(handoff.status): \(handoff.handoffId)"
                errorText = nil
                gatewayError = nil
                onCheckoutPrepared(handoff.handoffId)
            } catch {
                gatewayError = error as? HttpCartGatewayError
                errorText = cartErrorText(error)
            }
            isBusy = false
        }
    }

    private func cartErrorText(_ error: Error) -> String {
        guard let gatewayError = error as? HttpCartGatewayError else {
            return error.localizedDescription
        }

        let details = gatewayError.fieldErrors
            .flatMap { (field, messages) in messages.map { "\(field): \($0)" } }
            .sorted()
        return ([gatewayError.localizedDescription] + details).joined(separator: "\n")
    }

    private func money(_ amountMinor: Int64, _ currencyCode: String) -> String {
        let formatter = NumberFormatter()
        formatter.numberStyle = .currency
        formatter.currencyCode = currencyCode
        return formatter.string(from: NSNumber(value: Double(amountMinor) / 100.0))
            ?? "\(currencyCode) \(Double(amountMinor) / 100.0)"
    }
}
