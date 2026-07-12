import Foundation

public struct CartFeatureBridge: Sendable {
    private let reader: any CartReader
    private let writer: any CartWriter
    private let checkoutGateway: any CartCheckoutGateway

    public init(
        reader: any CartReader,
        writer: any CartWriter,
        checkoutGateway: any CartCheckoutGateway
    ) {
        self.reader = reader
        self.writer = writer
        self.checkoutGateway = checkoutGateway
    }

    public func current() async throws -> CartPayload {
        try await LoadCartUseCase(reader: reader)()
    }

    public func add(_ request: CartAddItemRequest) async throws -> CartPayload {
        try await AddCartItemUseCase(writer: writer)(request)
    }

    public func update(_ request: CartUpdateItemQuantityRequest) async throws -> CartPayload {
        try await UpdateCartItemQuantityUseCase(writer: writer)(request)
    }

    public func omit(itemId: String) async throws -> CartPayload {
        try await OmitCartItemUseCase(writer: writer)(itemId: itemId)
    }

    public func checkoutHandoff() async throws -> CartCheckoutHandoffPayload {
        try await PrepareCartCheckoutHandoffUseCase(gateway: checkoutGateway)()
    }
}
