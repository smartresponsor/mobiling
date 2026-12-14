package app.mobiling.client.data.vendor.profile

import app.mobiling.client.contract.vendor.profile.VendorMobileProfilePayload
import app.mobiling.client.contract.vendor.profile.VendorMobileProfileUpdateRequest

interface VendorProfileGateway {
    suspend fun loadVendorProfile(vendorId: String): VendorMobileProfilePayload
    suspend fun updateVendorProfile(vendorId: String, request: VendorMobileProfileUpdateRequest): VendorMobileProfilePayload
}
