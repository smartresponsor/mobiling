package app.mobiling.client.cart

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import app.mobiling.client.design.MobileDesignSystem
import app.mobiling.client.contract.cart.CartMobilePayload
import app.mobiling.client.contract.cart.CartUpdateItemQuantityRequest
import app.mobiling.client.data.cart.CartGatewayException
import kotlinx.coroutines.launch

@Composable
fun CartMobileScreen(
    cartFeatureBridge: CartFeatureBridge? = null,
    onCheckoutPrepared: (String) -> Unit = {},
) {
    var cart by remember { mutableStateOf<CartMobilePayload?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var gatewayError by remember { mutableStateOf<CartGatewayException?>(null) }
    var busy by remember { mutableStateOf(false) }
    var checkoutStatus by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun execute(operation: suspend () -> CartMobilePayload) {
        if (busy || cartFeatureBridge == null) return
        scope.launch {
            if (busy) return@launch
            busy = true
            try {
                cart = operation()
                checkoutStatus = null
                error = null
                gatewayError = null
            } catch (exception: Exception) {
                gatewayError = exception as? CartGatewayException
                error = cartErrorMessage(exception)
            } finally {
                busy = false
            }
        }
    }

    fun refresh() = execute { cartFeatureBridge!!.current() }

    LaunchedEffect(cartFeatureBridge) {
        refresh()
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(MobileDesignSystem.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(MobileDesignSystem.spacing.sm),
    ) {
        Text("Cart", fontWeight = FontWeight.Bold)
        Text(error ?: checkoutStatus ?: "Current cart status: ${cart?.status ?: if (busy) "loading" else "not loaded"}")
        if (!busy && (gatewayError?.isConflict == true || gatewayError?.isUnavailable == true)) {
            Button(onClick = { refresh() }) {
                Text(if (gatewayError?.isConflict == true) "Reload latest cart" else "Retry cart")
            }
        }

        if (!busy && error == null && cart?.items?.isEmpty() == true) {
            Text("Your cart is empty.")
        }

        cart?.items.orEmpty().forEach { item ->
            ListItem(
                headlineContent = { Text(item.title) },
                supportingContent = {
                    Column(verticalArrangement = Arrangement.spacedBy(MobileDesignSystem.spacing.xs)) {
                        Text("${item.quantity} × ${money(item.unitPriceMinor, item.currencyCode)}")
                        Row(horizontalArrangement = Arrangement.spacedBy(MobileDesignSystem.spacing.sm)) {
                            Button(
                                enabled = !busy && item.quantity > 1,
                                onClick = {
                                    execute {
                                        cartFeatureBridge!!.update(CartUpdateItemQuantityRequest(item.itemId, item.quantity - 1))
                                    }
                                },
                            ) { Text("−") }
                            Button(
                                enabled = !busy,
                                onClick = {
                                    execute {
                                        cartFeatureBridge!!.update(CartUpdateItemQuantityRequest(item.itemId, item.quantity + 1))
                                    }
                                },
                            ) { Text("+") }
                            Button(
                                enabled = !busy,
                                onClick = { execute { cartFeatureBridge!!.remove(item.itemId) } },
                            ) { Text("Remove") }
                        }
                    }
                },
                trailingContent = { Text(money(item.lineTotalMinor, item.currencyCode)) },
            )
        }

        Text("Total: ${money(cart?.totalMinor ?: 0L, cart?.currencyCode ?: "USD")}")
        Row(horizontalArrangement = Arrangement.spacedBy(MobileDesignSystem.spacing.sm)) {
            Button(enabled = !busy, onClick = { refresh() }) {
                Text(if (busy) "Working…" else "Refresh")
            }
            Button(
                enabled = !busy && cart?.items.orEmpty().isNotEmpty(),
                onClick = {
                    if (cartFeatureBridge == null || busy) return@Button
                    scope.launch {
                        if (busy) return@launch
                        busy = true
                        try {
                            val handoff = cartFeatureBridge.checkoutHandoff()
                            checkoutStatus = "Checkout ${handoff.status}: ${handoff.handoffId}"
                            error = null
                            onCheckoutPrepared(handoff.handoffId)
                        } catch (exception: Exception) {
                            error = cartErrorMessage(exception)
                        } finally {
                            busy = false
                        }
                    }
                },
            ) { Text("Checkout") }
        }
    }
}

private fun cartErrorMessage(exception: Exception): String = when (exception) {
    is CartGatewayException -> buildString {
        append("${exception.code}: ${exception.message}")
        val details = exception.fieldErrors.entries.flatMap { (field, messages) ->
            messages.map { message -> "$field: $message" }
        }
        if (details.isNotEmpty()) append("\n${details.joinToString("\n")}")
    }
    else -> exception.message ?: "Cart is unavailable."
}

private fun money(amountMinor: Long, currencyCode: String): String =
    "$currencyCode ${amountMinor / 100}.${(amountMinor % 100).toString().padStart(2, '0')}"
