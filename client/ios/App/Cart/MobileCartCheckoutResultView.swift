import SwiftUI

public struct MobileCartCheckoutResultView: View {
    private let handoffId: String
    private let onReturnToCart: () -> Void

    public init(handoffId: String, onReturnToCart: @escaping () -> Void) {
        self.handoffId = handoffId
        self.onReturnToCart = onReturnToCart
    }

    public var body: some View {
        List {
            Section("Checkout handoff") {
                Text("The cart was prepared for checkout.")
                Text("Handoff reference: \(handoffId)")
                Text("Payment and committed order creation remain outside Carting.")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }

            Button("Return to cart", action: onReturnToCart)
        }
        .navigationTitle("Checkout")
    }
}
