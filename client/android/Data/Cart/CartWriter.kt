package app.mobiling.client.data.cart

import app.mobiling.client.contract.cart.CartAddItemRequest
import app.mobiling.client.contract.cart.CartMobilePayload
import app.mobiling.client.contract.cart.CartUpdateItemQuantityRequest

/**
 * Marketing America Corp. Oleksandr Tishchenko
 */
interface CartWriter {
    suspend fun addItem(request: CartAddItemRequest): CartMobilePayload
    suspend fun updateItemQuantity(request: CartUpdateItemQuantityRequest): CartMobilePayload
    suspend fun removeItem(itemId: String): CartMobilePayload
}
