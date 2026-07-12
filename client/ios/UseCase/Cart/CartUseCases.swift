import Foundation

public struct LoadCartUseCase {
    private let reader: any CartReader

    public init(reader: any CartReader) {
        self.reader = reader
    }

    public func callAsFunction() async throws -> CartPayload {
        try await reader.currentCart()
    }
}

public struct AddCartItemUseCase {
    private let writer: any CartWriter

    public init(writer: any CartWriter) {
        self.writer = writer
    }

    public func callAsFunction(_ request: CartAddItemRequest) async throws -> CartPayload {
        try await writer.addItem(request)
    }
}

public struct UpdateCartItemQuantityUseCase {
    private let writer: any CartWriter

    public init(writer: any CartWriter) {
        self.writer = writer
    }

    public func callAsFunction(_ request: CartUpdateItemQuantityRequest) async throws -> CartPayload {
        try await writer.updateItemQuantity(request)
    }
}

public struct OmitCartItemUseCase {
    private let writer: any CartWriter

    public init(writer: any CartWriter) {
        self.writer = writer
    }

    public func callAsFunction(itemId: String) async throws -> CartPayload {
        try await writer.omitItem(itemId: itemId)
    }
}

public struct PrepareCartCheckoutHandoffUseCase {
    private let gateway: any CartCheckoutGateway

    public init(gateway: any CartCheckoutGateway) {
        self.gateway = gateway
    }

    public func callAsFunction() async throws -> CartCheckoutHandoffPayload {
        try await gateway.prepareCheckoutHandoff()
    }
}
