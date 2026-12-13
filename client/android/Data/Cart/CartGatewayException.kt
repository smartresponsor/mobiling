package app.mobiling.client.data.cart

class CartGatewayException(
    val code: String,
    val status: Int,
    override val message: String,
    val fieldErrors: Map<String, List<String>> = emptyMap(),
) : IllegalStateException(message) {
    val isConflict: Boolean get() = status == 409
    val isValidationFailure: Boolean get() = status == 422
    val isUnavailable: Boolean get() = status == 503
}
