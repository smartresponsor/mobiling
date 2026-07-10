package app.mobiling.client.data.catalog

import app.mobiling.client.contract.catalog.browse.CatalogListNodeQuery
import app.mobiling.client.contract.catalog.browse.CatalogNodeSummary
import app.mobiling.client.contract.catalog.detail.CatalogNodeDetailPayload
import app.mobiling.client.data.catalog.browse.CatalogBrowseGateway
import app.mobiling.client.data.catalog.detail.CatalogNodeDetailGateway
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder

/**
 * Marketing America Corp. Oleksandr Tishchenko
 */
class CatalogHttpGateway(
    private val baseUrl: String,
    private val client: OkHttpClient = OkHttpClient(),
) : CatalogBrowseGateway, CatalogNodeDetailGateway {
    override suspend fun listNodes(query: CatalogListNodeQuery): List<CatalogNodeSummary> {
        val path = if (query.searchText == null) {
            "/catalog${queryString(query)}"
        } else {
            "/catalog/search${queryString(query)}"
        }

        val json = sendCatalogRequest(path)
        val nodes = json.optJSONArray("nodes") ?: return emptyList()

        return (0 until nodes.length()).mapNotNull { index ->
            nodes.optJSONObject(index)?.let(::nodeFrom)
        }
    }

    override suspend fun loadNodeDetail(nodeId: String): CatalogNodeDetailPayload {
        val json = sendCatalogRequest("/catalog/node/${encode(nodeId)}")
        val node = json.optJSONObject("node")?.let(::nodeFrom) ?: CatalogNodeSummary(
            nodeId = nodeId,
            parentNodeId = null,
            title = "Catalog node",
            slug = null,
            childCount = 0,
            productCount = 0,
        )

        return CatalogNodeDetailPayload(
            node = node,
            description = stringOrNull(json, "description"),
            breadcrumbLabels = stringList(json, "breadcrumbLabels"),
            featuredProductIds = stringList(json, "featuredProductIds"),
        )
    }

    private fun queryString(query: CatalogListNodeQuery): String {
        val params = mutableListOf<String>()
        query.parentNodeId?.takeIf { it.isNotBlank() }?.let { params += "parentNodeId=${encode(it)}" }
        query.searchText?.takeIf { it.isNotBlank() }?.let { params += "q=${encode(it)}" }
        if (query.includeEmptyNodes) {
            params += "includeEmptyNodes=true"
        }

        return if (params.isEmpty()) "" else "?${params.joinToString("&")}"
    }

    private fun nodeFrom(json: JSONObject): CatalogNodeSummary = CatalogNodeSummary(
        nodeId = json.optString(
            "nodeId",
            json.optString("catalogNodeId", json.optString("categoryId", json.optString("id", "catalog-node-unavailable"))),
        ),
        parentNodeId = stringOrNull(json, "parentNodeId") ?: stringOrNull(json, "parentId"),
        title = json.optString("title", json.optString("name", json.optString("label", "Untitled catalog node"))),
        slug = stringOrNull(json, "slug"),
        childCount = json.optInt("childCount", json.optInt("childrenCount", 0)),
        productCount = if (json.has("productCount")) json.optInt("productCount") else null,
    )

    private fun sendCatalogRequest(path: String): JSONObject {
        val request = Request.Builder()
            .url(normalizedBaseUrl() + path)
            .header("Accept", "application/json")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("Mobile catalog request failed with HTTP ${response.code}.")
            }

            return if (responseBody.isBlank()) JSONObject() else JSONObject(responseBody)
        }
    }

    private fun stringList(json: JSONObject, key: String): List<String> {
        val array = json.optJSONArray(key) ?: return emptyList()

        return (0 until array.length()).mapNotNull { index ->
            array.optString(index).trim().takeUnless { it.isBlank() || it == "null" }
        }
    }

    private fun stringOrNull(json: JSONObject, key: String): String? =
        json.optString(key).trim().takeUnless { it.isBlank() || it == "null" }

    private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())

    private fun normalizedBaseUrl(): String = baseUrl.trimEnd('/')
}
