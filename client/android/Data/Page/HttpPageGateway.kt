package app.mobiling.client.data.page

import app.mobiling.client.contract.page.MobilePageAcceptancePayload
import app.mobiling.client.contract.page.MobilePageAction
import app.mobiling.client.contract.page.MobilePagePayload
import app.mobiling.client.contract.page.MobilePageSummary
import okhttp3.MediaType.Companion.toMediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder

class HttpPageGateway(
    private val baseUrl: String,
    private val client: OkHttpClient = OkHttpClient(),
) : PageGateway {
    override suspend fun listPages(): List<MobilePageSummary> {
        val json = sendPageRequest("/page")
        val pages = json.optJSONArray("pages") ?: return emptyList()

        return (0 until pages.length()).mapNotNull { index -> pages.optJSONObject(index)?.let(::summaryFrom) }
    }

    override suspend fun loadPage(slug: String): MobilePagePayload = pageFrom(sendPageRequest("/page/${encode(slug)}"), slug)

    override suspend fun acceptPage(slug: String, revisionNumber: Int, checksum: String): MobilePageAcceptancePayload {
        val body = JSONObject().put("revisionNumber", revisionNumber).put("checksum", checksum)
        val json = sendPageRequest("/page/${encode(slug)}/accept", "POST", body)

        return MobilePageAcceptancePayload(
            status = json.optString("status", "accepted"),
            slug = json.optString("slug", slug),
            accepted = json.optBoolean("accepted", true),
            acceptedAt = stringOrNull(json, "acceptedAt"),
        )
    }

    private fun summaryFrom(json: JSONObject): MobilePageSummary = MobilePageSummary(
        code = json.optString("code", json.optString("id", "page-unavailable")),
        slug = json.optString("slug", "unavailable"),
        title = json.optString("title", "Untitled page"),
        kind = stringOrNull(json, "kind"),
        status = stringOrNull(json, "status"),
        updatedAt = stringOrNull(json, "updatedAt"),
    )

    private fun pageFrom(json: JSONObject, fallbackSlug: String): MobilePagePayload = MobilePagePayload(
        code = json.optString("code", fallbackSlug),
        slug = json.optString("slug", fallbackSlug),
        title = json.optString("title", "Untitled page"),
        kind = stringOrNull(json, "kind"),
        status = stringOrNull(json, "status"),
        revisionNumber = if (json.has("revisionNumber") && !json.isNull("revisionNumber")) json.optInt("revisionNumber") else null,
        bodyHtml = stringOrNull(json, "bodyHtml"),
        bodyText = json.optString("bodyText", ""),
        checksum = stringOrNull(json, "checksum"),
        publishedAt = stringOrNull(json, "publishedAt"),
        updatedAt = stringOrNull(json, "updatedAt"),
        acceptanceRequired = json.optBoolean("acceptanceRequired", false),
        accepted = json.optBoolean("accepted", false),
        actions = pageActions(json),
    )

    private fun pageActions(json: JSONObject): List<MobilePageAction> {
        val actions = json.optJSONArray("actions") ?: return emptyList()

        return (0 until actions.length()).mapNotNull { index ->
            actions.optJSONObject(index)?.let { action ->
                MobilePageAction(
                    key = action.optString("key", "action"),
                    label = action.optString("label", "Action"),
                    enabled = action.optBoolean("enabled", true),
                    route = stringOrNull(action, "route"),
                    action = stringOrNull(action, "action"),
                )
            }
        }
    }

    private suspend fun sendPageRequest(path: String, method: String = "GET", body: JSONObject? = null): JSONObject = withContext(Dispatchers.IO) {
        val builder = Request.Builder().url(baseUrl.trimEnd('/') + path).header("Accept", "application/json")
        val request = if (method == "POST") {
            builder.post((body ?: JSONObject()).toString().toRequestBody("application/json".toMediaType())).build()
        } else {
            builder.get().build()
        }

        client.newCall(request).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IllegalStateException("Mobile page request failed with HTTP ${response.code}.")
            return@withContext if (responseBody.isBlank()) JSONObject() else JSONObject(responseBody)
        }
    }

    private fun stringOrNull(json: JSONObject, key: String): String? = json.optString(key).trim().takeUnless { it.isBlank() || it == "null" }

    private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())
}
