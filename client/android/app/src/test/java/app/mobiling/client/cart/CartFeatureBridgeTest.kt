package app.mobiling.client.cart

import app.mobiling.client.contract.cart.CartAddItemRequest
import app.mobiling.client.contract.cart.CartCheckoutHandoffPayload
import app.mobiling.client.contract.cart.CartMobilePayload
import app.mobiling.client.contract.cart.CartUpdateItemQuantityRequest
import app.mobiling.client.data.cart.CartCheckoutGateway
import app.mobiling.client.data.cart.CartReader
import app.mobiling.client.data.cart.CartWriter
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class CartFeatureBridgeTest {
    @Test
    fun delegatesAllOperations() = runTest {
        val cart = CartMobilePayload(
            cartId = "cart-1",
            cartToken = "token-1",
            ownerReference = null,
            status = "active",
            currencyCode = "USD",
            itemCount = 0,
            subtotalMinor = 0,
            totalMinor = 0,
            items = emptyList(),
            expiresAt = null,
            updatedAt = null,
        )
        val gateway = RecordingGateway(cart)
        val bridge = CartFeatureBridge(gateway, gateway, gateway)

        assertEquals(cart, bridge.current())
        bridge.add(CartAddItemRequest("offer-1", 2))
        bridge.update(CartUpdateItemQuantityRequest("item-1", 3))
        bridge.remove("item-1")
        assertEquals("handoff-1", bridge.checkoutHandoff().handoffId)
        assertEquals("offer-1", gateway.added?.offerReference)
        assertEquals(3, gateway.updated?.quantity)
        assertEquals("item-1", gateway.removedItemId)
        assertEquals(1, gateway.checkoutCalls)
    }

    private class RecordingGateway(private val cart: CartMobilePayload) :
        CartReader, CartWriter, CartCheckoutGateway {
        var added: CartAddItemRequest? = null
        var updated: CartUpdateItemQuantityRequest? = null
        var removedItemId: String? = null
        var checkoutCalls = 0

        override suspend fun currentCart(): CartMobilePayload = cart

        override suspend fun addItem(request: CartAddItemRequest): CartMobilePayload {
            added = request
            return cart
        }

        override suspend fun updateItemQuantity(request: CartUpdateItemQuantityRequest): CartMobilePayload {
            updated = request
            return cart
        }

        override suspend fun removeItem(itemId: String): CartMobilePayload {
            removedItemId = itemId
            return cart
        }

        override suspend fun prepareCheckoutHandoff(): CartCheckoutHandoffPayload {
            checkoutCalls += 1
            return CartCheckoutHandoffPayload(
                "cart-1", "token-1", "handoff-1", null, "prepared", null,
            )
        }
    }
}
