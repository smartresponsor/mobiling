package app.mobiling.client.data.cart

import app.mobiling.client.contract.cart.CartAddItemRequest
import app.mobiling.client.contract.cart.CartCheckoutHandoffPayload
import app.mobiling.client.contract.cart.CartItemPayload
import app.mobiling.client.contract.cart.CartMobilePayload
import app.mobiling.client.contract.cart.CartUpdateItemQuantityRequest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/**
 * Marketing America Corp. Oleksandr Tishchenko
 */
class CartHttpGateway(
    private val baseUrl: String,
    private val tokenStore: CartTokenStore? = null,
    private val client: OkHttpClient = OkHttpClient(),
) : CartReader, CartWriter, CartCheckoutGateway {
    private val jsonMediaType = "application/json".toMediaType()
    private var cartToken: String? = null

    override suspend fun currentCart(): CartMobilePayload = cartFrom(
        sendCartRequest(method = "GET", path = "/cart/current", body = null),
    )

    override suspend fun addItem(request: CartAddItemRequest): CartMobilePayload {
        val body = JSONObject()
            .put("offerReference", request.offerReference)
            .put("quantity", request.quantity)

        request.title?.let { body.put("title", it) }
        request.unitPriceMinor?.let { body.put("unitPriceMinor", it) }
        request.currencyCode?.let { body.put("currencyCode", it) }

        return cartFrom(sendCartRequest(method = "POST", path = "/cart/item", body = body))
    }

    override suspend fun updateItemQuantity(request: CartUpdateItemQuantityRequest): CartMobilePayload {
        val body = JSONObject().put("quantity", request.quantity)
        return cartFrom(sendCartRequest(method = "POST", path = "/cart/item/quantity/${request.itemId}", body = body))
    }

    override suspend fun removeItem(itemId: String): CartMobilePayload = cartFrom(
        sendCartRequest(method = "POST", path = "/cart/item/omit/$itemId", body = null),
    )

    override suspend fun prepareCheckoutHandoff(): CartCheckoutHandoffPayload = handoffFrom(
        sendCartRequest(method = "POST", path = "/cart/checkout-handoff", body = null),
    )

    private suspend fun cartFrom(json: JSONObject): CartMobilePayload {
        val array = json.optJSONArray("items")
        val items = (0 until (array?.length() ?: 0)).mapNotNull { index ->
            array?.optJSONObject(index)?.let(::itemFrom)
        }

        val payload = CartMobilePayload(
            cartId = stringOrNull(json, "cartId"),
            cartToken = json.optString("cartToken", ""),
            ownerReference = stringOrNull(json, "ownerReference"),
            status = json.optString("status", "active"),
            currencyCode = json.optString("currencyCode", "USD"),
            itemCount = json.optInt("itemCount", items.size),
            subtotalMinor = json.optLong("subtotalMinor", 0L),
            totalMinor = json.optLong("totalMinor", 0L),
            items = items,
            expiresAt = stringOrNull(json, "expiresAt"),
            updatedAt = stringOrNull(json, "updatedAt"),
        )
        cartToken = payload.cartToken.takeIf { it.isNotBlank() }
        cartToken?.let { tokenStore?.write(it) }

        return payload
    }

    private fun itemFrom(json: JSONObject): CartItemPayload = CartItemPayload(
        itemId = json.optString("itemId", ""),
        offerReference = json.optString("offerReference", ""),
        title = json.optString("title", "Cart item"),
        unitPriceMinor = json.optLong("unitPriceMinor", 0L),
        currencyCode = json.optString("currencyCode", "USD"),
        quantity = json.optInt("quantity", 1),
        lineTotalMinor = json.optLong("lineTotalMinor", 0L),
    )

    private suspend fun handoffFrom(json: JSONObject): CartCheckoutHandoffPayload {
        val payload = CartCheckoutHandoffPayload(
            cartId = stringOrNull(json, "cartId"),
            cartToken = json.optString("cartToken", cartToken.orEmpty()),
            handoffId = json.optString("handoffId", ""),
            checkoutUrl = stringOrNull(json, "checkoutUrl"),
            status = json.optString("status", "prepared"),
            expiresAt = stringOrNull(json, "expiresAt"),
        )
        cartToken = payload.cartToken.takeIf { it.isNotBlank() } ?: cartToken
        cartToken?.let { tokenStore?.write(it) }

        return payload
    }

    private fun stringOrNull(json: JSONObject, key: String): String? =
        json.optString(key).trim().takeUnless { it.isBlank() || it == "null" }

    private suspend fun sendCartRequest(method: String, path: String, body: JSONObject?): JSONObject {
        if (cartToken == null) {
            cartToken = tokenStore?.read()
        }

        val requestBuilder = Request.Builder()
            .url(normalizedBaseUrl() + path)
            .header("Accept", "application/json")
        cartToken?.let { requestBuilder.header("X-Cart-Token", it) }

        if (body == null) {
            when (method) {
                "GET" -> requestBuilder.get()
                "POST" -> requestBuilder.post(ByteArray(0).toRequestBody(null))
                "DELETE" -> requestBuilder.delete()
                else -> throw IllegalArgumentException("Unsupported cart method: $method")
            }
        } else {
            val requestBody = body.toString().toRequestBody(jsonMediaType)
            when (method) {
                "POST" -> requestBuilder.post(requestBody)
                "PATCH" -> requestBuilder.patch(requestBody)
                else -> throw IllegalArgumentException("Unsupported cart method with body: $method")
            }
        }

        client.newCall(requestBuilder.build()).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val errorJson = responseBody.takeIf { it.isNotBlank() }?.let {
                    runCatching { JSONObject(it) }.getOrNull()
                }
                val fieldErrors = mutableMapOf<String, List<String>>()
                val fieldErrorsJson = errorJson?.optJSONObject("fieldErrors")
                fieldErrorsJson?.keys()?.forEach { key ->
                    val values = fieldErrorsJson.optJSONArray(key)
                    fieldErrors[key] = (0 until (values?.length() ?: 0)).mapNotNull(values::optString)
                }
                throw CartGatewayException(
                    code = errorJson?.optString("code")?.takeIf { it.isNotBlank() } ?: "carting_api_error",
                    status = response.code,
                    message = errorJson?.optString("message")?.takeIf { it.isNotBlank() }
                        ?: "Mobile cart request failed with HTTP ${response.code}.",
                    fieldErrors = fieldErrors,
                )
            }

            return if (responseBody.isBlank()) JSONObject() else JSONObject(responseBody)
        }
    }

    private fun normalizedBaseUrl(): String = baseUrl.trimEnd('/')
}
