import Foundation

public struct CartItemPayload: Sendable, Equatable, Identifiable {
    public let itemId: String
    public let offerReference: String
    public let title: String
    public let unitPriceMinor: Int64
    public let currencyCode: String
    public let quantity: Int
    public let lineTotalMinor: Int64

    public var id: String { itemId }
}

public struct CartPayload: Sendable, Equatable {
    public let cartId: String?
    public let cartToken: String
    public let ownerReference: String?
    public let status: String
    public let currencyCode: String
    public let itemCount: Int
    public let subtotalMinor: Int64
    public let totalMinor: Int64
    public let items: [CartItemPayload]
    public let expiresAt: String?
    public let updatedAt: String?
}

public struct CartAddItemRequest: Sendable, Equatable {
    public let offerReference: String
    public let quantity: Int

    public init(offerReference: String, quantity: Int = 1) {
        self.offerReference = offerReference
        self.quantity = quantity
    }
}

public struct CartUpdateItemQuantityRequest: Sendable, Equatable {
    public let itemId: String
    public let quantity: Int
}

public struct CartCheckoutHandoffPayload: Sendable, Equatable {
    public let cartId: String?
    public let cartToken: String
    public let handoffId: String
    public let checkoutUrl: String?
    public let status: String
    public let expiresAt: String?
}

public protocol CartReader: Sendable {
    func currentCart() async throws -> CartPayload
}

public protocol CartWriter: Sendable {
    func addItem(_ request: CartAddItemRequest) async throws -> CartPayload
    func updateItemQuantity(_ request: CartUpdateItemQuantityRequest) async throws -> CartPayload
    func omitItem(itemId: String) async throws -> CartPayload
}

public protocol CartCheckoutGateway: Sendable {
    func prepareCheckoutHandoff() async throws -> CartCheckoutHandoffPayload
}
