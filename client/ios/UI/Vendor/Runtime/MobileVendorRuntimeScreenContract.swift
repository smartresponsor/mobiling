import Foundation

public struct MobileVendorRuntimeScreenContract: Sendable {
    public let vendorId: String
    public let financeStatus: String?
    public let operationalStatus: String?
    public let integrationStatus: String?
    public let alertCount: Int
    public let readyForOperations: Bool

    public init(payload: MobileVendorRuntimePayload) {
        vendorId = payload.vendorId
        financeStatus = payload.financeStatus
        operationalStatus = payload.operationalStatus
        integrationStatus = payload.integrationStatus
        alertCount = payload.alertCount
        readyForOperations = payload.readyForOperations
    }
}
