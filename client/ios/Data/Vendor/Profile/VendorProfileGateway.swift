import Foundation

public protocol VendorProfileGateway {
    func loadVendorProfile(vendorId: String) async throws -> MobileVendorProfilePayload
    func updateVendorProfile(vendorId: String, request: MobileVendorProfileUpdateRequest) async throws -> MobileVendorProfilePayload
}
