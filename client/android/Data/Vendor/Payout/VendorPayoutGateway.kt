package app.mobiling.client.data.vendor.payout

import app.mobiling.client.contract.vendor.payout.VendorMobilePayoutPayload
import app.mobiling.client.contract.vendor.payout.VendorMobilePayoutRequestHandoffPayload
import app.mobiling.client.contract.vendor.payout.VendorMobilePayoutRequestHandoffRequest

interface VendorPayoutGateway {
    suspend fun loadVendorPayout(vendorId: String): VendorMobilePayoutPayload
    suspend fun requestVendorPayoutHandoff(vendorId: String, request: VendorMobilePayoutRequestHandoffRequest): VendorMobilePayoutRequestHandoffPayload
}
