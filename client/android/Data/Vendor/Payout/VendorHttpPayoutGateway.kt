package app.mobiling.client.data.vendor.payout

import app.mobiling.client.contract.vendor.payout.VendorMobilePayoutPayload
import app.mobiling.client.contract.vendor.payout.VendorMobilePayoutRequestHandoffPayload
import app.mobiling.client.contract.vendor.payout.VendorMobilePayoutRequestHandoffRequest
import okhttp3.MediaType.Companion.toMediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

class VendorHttpPayoutGateway(
    private val baseUrl: String,
    private val client: OkHttpClient = OkHttpClient(),
) : VendorPayoutGateway {
    private val jsonMediaType = "application/json".toMediaType()

    override suspend fun loadVendorPayout(vendorId: String): VendorMobilePayoutPayload = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(baseUrl.trimEnd('/') + "/vendor/payout/" + vendorId)
            .header("Accept", "application/json")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) { throw IllegalStateException("Vendor payout unavailable.") }
            return@withContext payloadFrom(vendorId, body)
        }
    }

    override suspend fun requestVendorPayoutHandoff(
        vendorId: String,
        request: VendorMobilePayoutRequestHandoffRequest,
    ): VendorMobilePayoutRequestHandoffPayload = withContext(Dispatchers.IO) {
        val body = JSONObject()
        body.put("requestedAmount", request.requestedAmount ?: JSONObject.NULL)
        body.put("currency", request.currency?.trim()?.takeIf { it.isNotEmpty() } ?: JSONObject.NULL)
        body.put("note", request.note?.trim()?.takeIf { it.isNotEmpty() } ?: JSONObject.NULL)

        val httpRequest = Request.Builder()
            .url(baseUrl.trimEnd('/') + "/vendor/payout/" + vendorId + "/request-handoff")
            .header("Accept", "application/json")
            .post(body.toString().toRequestBody(jsonMediaType))
            .build()

        client.newCall(httpRequest).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) { throw IllegalStateException("Vendor payout request handoff unavailable.") }
            val json = JSONObject(responseBody)
            return@withContext VendorMobilePayoutRequestHandoffPayload(
                vendorId = text(json, "vendorId") ?: vendorId,
                status = text(json, "status") ?: "requested",
                handoffOwner = text(json, "handoffOwner") ?: "Paying",
                handoffMode = text(json, "handoffMode") ?: "paying_payout_request",
                nextAction = text(json, "nextAction"),
                payoutRequestId = text(json, "payoutRequestId"),
            )
        }
    }

    private fun payloadFrom(fallbackVendorId: String, body: String): VendorMobilePayoutPayload {
        val json = JSONObject(body)
        return VendorMobilePayoutPayload(
            vendorId = text(json, "vendorId") ?: fallbackVendorId,
            payoutStatus = text(json, "payoutStatus"),
            currency = text(json, "currency"),
            availableAmount = json.optDouble("availableAmount", 0.0),
            pendingAmount = json.optDouble("pendingAmount", 0.0),
            payoutAccountLabel = text(json, "payoutAccountLabel"),
        )
    }

    private fun text(source: JSONObject, key: String): String? =
        if (source.isNull(key)) null else source.optString(key).trim().takeIf { it.isNotEmpty() }
}
