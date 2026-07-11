import Foundation

public struct MobileVendorRuntimePayload: Sendable {
    public let vendorId: String
    public let financeStatus: String?
    public let operationalStatus: String?
    public let integrationStatus: String?
    public let alertCount: Int
    public let readyForOperations: Bool
}
