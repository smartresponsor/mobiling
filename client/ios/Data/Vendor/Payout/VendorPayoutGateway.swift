import Foundation

public protocol VendorPayoutGateway {
    func loadVendorPayout(vendorId: String) async throws -> MobileVendorPayoutPayload
    func requestVendorPayoutHandoff(vendorId: String, request: MobileVendorPayoutRequestHandoffRequest) async throws -> MobileVendorPayoutRequestHandoffPayload
}
