package app.mobiling.client.cart

import app.mobiling.client.data.cart.CartGatewayException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CartGatewayExceptionTest {
    @Test
    fun classifiesConflictValidationAndUnavailableStatuses() {
        val conflict = CartGatewayException("cart_conflict", 409, "Cart changed.")
        val validation = CartGatewayException(
            "cart_validation_failed",
            422,
            "Quantity is invalid.",
            mapOf("quantity" to listOf("Must be at least 1.")),
        )
        val unavailable = CartGatewayException("carting_api_unavailable", 503, "Unavailable.")

        assertTrue(conflict.isConflict)
        assertFalse(conflict.isValidationFailure)
        assertFalse(conflict.isUnavailable)

        assertFalse(validation.isConflict)
        assertTrue(validation.isValidationFailure)
        assertFalse(validation.isUnavailable)
        assertTrue(validation.fieldErrors["quantity"].orEmpty().isNotEmpty())

        assertFalse(unavailable.isConflict)
        assertFalse(unavailable.isValidationFailure)
        assertTrue(unavailable.isUnavailable)
    }
}
