package app.mobiling.client.data.vendor.runtime

import app.mobiling.client.contract.vendor.runtime.VendorMobileRuntimePayload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

class VendorHttpRuntimeGateway(
    private val baseUrl: String,
    private val client: OkHttpClient = OkHttpClient(),
) : VendorRuntimeGateway {
    override suspend fun loadVendorRuntime(vendorId: String): VendorMobileRuntimePayload = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(normalizedBaseUrl() + "/vendor/runtime/" + vendorId.encodePathSegment())
            .header("Accept", "application/json")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("Mobile vendor runtime request failed with HTTP ${response.code}.")
            }

            return@withContext payloadFrom(vendorId, responseBody)
        }
    }

    private fun payloadFrom(fallbackVendorId: String, responseBody: String): VendorMobileRuntimePayload {
        val json = JSONObject(responseBody)

        return VendorMobileRuntimePayload(
            vendorId = nullableString(json, "vendorId") ?: fallbackVendorId,
            financeStatus = nullableString(json, "financeStatus"),
            operationalStatus = nullableString(json, "operationalStatus"),
            integrationStatus = nullableString(json, "integrationStatus"),
            alertCount = json.optInt("alertCount", 0).coerceAtLeast(0),
            readyForOperations = json.optBoolean("readyForOperations", false),
        )
    }

    private fun nullableString(source: JSONObject, key: String): String? =
        if (source.isNull(key)) null else source.optString(key).trim().takeIf { it.isNotEmpty() }

    private fun normalizedBaseUrl(): String = baseUrl.trimEnd('/')

    private fun String.encodePathSegment(): String =
        java.net.URLEncoder.encode(this, Charsets.UTF_8.name()).replace("+", "%20")
}
