package app.mobiling.client.ui.vendor.runtime

import app.mobiling.client.contract.vendor.runtime.VendorMobileRuntimePayload

data class VendorMobileRuntimeScreenContract(
    val vendorId: String,
    val financeStatus: String?,
    val operationalStatus: String?,
    val integrationStatus: String?,
    val alertCount: Int,
    val readyForOperations: Boolean,
) {
    companion object {
        fun from(payload: VendorMobileRuntimePayload): VendorMobileRuntimeScreenContract =
            VendorMobileRuntimeScreenContract(
                vendorId = payload.vendorId,
                financeStatus = payload.financeStatus,
                operationalStatus = payload.operationalStatus,
                integrationStatus = payload.integrationStatus,
                alertCount = payload.alertCount,
                readyForOperations = payload.readyForOperations,
            )
    }
}
