package app.mobiling.client.contract.cart

data class CartUpdateItemQuantityRequest(
    val itemId: String,
    val quantity: Int,
)
