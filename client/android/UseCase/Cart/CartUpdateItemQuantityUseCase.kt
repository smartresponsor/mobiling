package app.mobiling.client.usecase.cart

import app.mobiling.client.contract.cart.CartMobilePayload
import app.mobiling.client.contract.cart.CartUpdateItemQuantityRequest
import app.mobiling.client.data.cart.CartWriter

class CartUpdateItemQuantityUseCase(private val writer: CartWriter) {
    suspend operator fun invoke(request: CartUpdateItemQuantityRequest): CartMobilePayload = writer.updateItemQuantity(request)
}
