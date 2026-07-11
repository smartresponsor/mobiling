import Foundation

public struct MobileVendorPayoutPayload: Sendable {
    public let vendorId: String
    public let payoutStatus: String?
    public let currency: String?
    public let availableAmount: Double
    public let pendingAmount: Double
    public let payoutAccountLabel: String?
}

public struct MobileVendorPayoutRequestHandoffRequest: Sendable {
    public let requestedAmount: Double?
    public let currency: String?
    public let note: String?
}

public struct MobileVendorPayoutRequestHandoffPayload: Sendable {
    public let vendorId: String
    public let status: String
    public let handoffOwner: String
    public let handoffMode: String
    public let nextAction: String?
    public let payoutRequestId: String?
}
