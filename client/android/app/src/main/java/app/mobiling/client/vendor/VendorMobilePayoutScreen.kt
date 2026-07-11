package app.mobiling.client.vendor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.mobiling.client.contract.vendor.payout.VendorMobilePayoutRequestHandoffRequest
import app.mobiling.client.data.vendor.payout.VendorPayoutGateway
import app.mobiling.client.ui.vendor.payout.VendorMobilePayoutScreenContract
import app.mobiling.client.usecase.vendor.payout.VendorLoadPayoutUseCase
import app.mobiling.client.usecase.vendor.payout.VendorRequestPayoutHandoffUseCase
import kotlinx.coroutines.launch

@Composable
fun VendorMobilePayoutScreen(vendorId: String?, vendorPayoutGateway: VendorPayoutGateway?) {
    var payout by remember { mutableStateOf<VendorMobilePayoutScreenContract?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var handoffMessage by remember { mutableStateOf<String?>(null) }
    var requesting by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    LaunchedEffect(vendorId, vendorPayoutGateway) {
        payout = null; errorMessage = null
        if (vendorId.isNullOrBlank()) { errorMessage = "Payout requires an active vendor session."; return@LaunchedEffect }
        if (vendorPayoutGateway == null) { errorMessage = "Vendor payout gateway is not available."; return@LaunchedEffect }
        try { payout = VendorMobilePayoutScreenContract.from(VendorLoadPayoutUseCase(vendorPayoutGateway).load(vendorId)) } catch (exception: Exception) { errorMessage = exception.message ?: "Vendor payout is temporarily unavailable." }
    }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Vendor Payout", fontWeight = FontWeight.Bold) }
        when {
            errorMessage != null -> item { Text(errorMessage ?: "Vendor payout is temporarily unavailable.") }
            payout == null -> item { Text("Loading vendor payout...") }
            else -> item {
                val value = payout ?: return@item
                Text("Vendor ID: ${value.vendorId}\nStatus: ${value.payoutStatus ?: "—"}\nAccount: ${value.payoutAccountLabel ?: "—"}\nAvailable: ${amountLabel(value.availableAmount, value.currency)}\nPending: ${amountLabel(value.pendingAmount, value.currency)}")
                Button(
                    enabled = !requesting,
                    onClick = {
                        val activeVendorId = vendorId ?: return@Button
                        val gateway = vendorPayoutGateway ?: return@Button
                        requesting = true
                        handoffMessage = null
                        coroutineScope.launch {
                            try {
                                val handoff = VendorRequestPayoutHandoffUseCase(gateway).request(
                                    activeVendorId,
                                    VendorMobilePayoutRequestHandoffRequest(
                                        requestedAmount = value.availableAmount.takeIf { it > 0.0 },
                                        currency = value.currency,
                                        note = null,
                                    ),
                                )
                                handoffMessage = "${handoff.handoffOwner}: ${handoff.nextAction ?: handoff.status}"
                            } catch (exception: Exception) {
                                handoffMessage = exception.message ?: "Vendor payout request handoff failed."
                            } finally {
                                requesting = false
                            }
                        }
                    },
                ) { Text(if (requesting) "Requesting..." else "Request payout") }
                handoffMessage?.let { Text(it) }
            }
        }
    }
}

private fun amountLabel(amount: Double, currency: String?): String = listOfNotNull(currency?.takeIf { it.isNotBlank() }, String.format("%.2f", amount)).joinToString(" ")
