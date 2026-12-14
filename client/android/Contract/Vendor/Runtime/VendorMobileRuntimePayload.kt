package app.mobiling.client.contract.vendor.runtime

data class VendorMobileRuntimePayload(
    val vendorId: String,
    val financeStatus: String?,
    val operationalStatus: String?,
    val integrationStatus: String?,
    val alertCount: Int,
    val readyForOperations: Boolean,
)
