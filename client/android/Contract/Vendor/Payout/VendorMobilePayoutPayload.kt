package app.mobiling.client.contract.vendor.payout

data class VendorMobilePayoutPayload(
    val vendorId: String,
    val payoutStatus: String?,
    val currency: String?,
    val availableAmount: Double,
    val pendingAmount: Double,
    val payoutAccountLabel: String?,
)

data class VendorMobilePayoutRequestHandoffRequest(
    val requestedAmount: Double?,
    val currency: String?,
    val note: String?,
)

data class VendorMobilePayoutRequestHandoffPayload(
    val vendorId: String,
    val status: String,
    val handoffOwner: String,
    val handoffMode: String,
    val nextAction: String?,
    val payoutRequestId: String?,
)
