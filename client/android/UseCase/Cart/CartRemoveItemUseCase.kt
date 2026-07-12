package app.mobiling.client.usecase.cart

import app.mobiling.client.contract.cart.CartMobilePayload
import app.mobiling.client.data.cart.CartWriter

class CartRemoveItemUseCase(private val writer: CartWriter) {
    suspend operator fun invoke(itemId: String): CartMobilePayload = writer.removeItem(itemId)
}
