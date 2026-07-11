package app.mobiling.client.usecase.vendor.runtime

import app.mobiling.client.contract.vendor.runtime.VendorMobileRuntimePayload
import app.mobiling.client.data.vendor.runtime.VendorRuntimeGateway

class VendorLoadRuntimeUseCase(
    private val gateway: VendorRuntimeGateway,
) {
    suspend operator fun invoke(vendorId: String): VendorMobileRuntimePayload =
        gateway.loadVendorRuntime(vendorId)
}
