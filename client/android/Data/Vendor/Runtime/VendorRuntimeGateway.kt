package app.mobiling.client.data.vendor.runtime

import app.mobiling.client.contract.vendor.runtime.VendorMobileRuntimePayload

interface VendorRuntimeGateway {
    suspend fun loadVendorRuntime(vendorId: String): VendorMobileRuntimePayload
}
