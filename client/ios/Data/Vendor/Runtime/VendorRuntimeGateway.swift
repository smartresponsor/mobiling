import Foundation

public protocol VendorRuntimeGateway {
    func loadVendorRuntime(vendorId: String) async throws -> MobileVendorRuntimePayload
}
