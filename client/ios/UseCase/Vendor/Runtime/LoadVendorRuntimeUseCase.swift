import Foundation

public struct LoadVendorRuntimeUseCase {
    private let gateway: VendorRuntimeGateway

    public init(gateway: VendorRuntimeGateway) {
        self.gateway = gateway
    }

    public func callAsFunction(vendorId: String) async throws -> MobileVendorRuntimePayload {
        try await gateway.loadVendorRuntime(vendorId: vendorId)
    }
}
