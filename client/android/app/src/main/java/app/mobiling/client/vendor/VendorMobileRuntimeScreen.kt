package app.mobiling.client.vendor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.mobiling.client.data.vendor.runtime.VendorRuntimeGateway
import app.mobiling.client.ui.vendor.runtime.VendorMobileRuntimeScreenContract
import app.mobiling.client.usecase.vendor.runtime.VendorLoadRuntimeUseCase

@Composable
fun VendorMobileRuntimeScreen(
    vendorId: String?,
    vendorRuntimeGateway: VendorRuntimeGateway?,
) {
    var runtime by remember { mutableStateOf<VendorMobileRuntimeScreenContract?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(vendorId, vendorRuntimeGateway) {
        runtime = null
        errorMessage = null

        if (vendorId.isNullOrBlank()) {
            errorMessage = "Runtime dashboard requires an active vendor session."
            return@LaunchedEffect
        }

        if (vendorRuntimeGateway == null) {
            errorMessage = "Vendor runtime gateway is not available."
            return@LaunchedEffect
        }

        try {
            runtime = VendorMobileRuntimeScreenContract.from(
                VendorLoadRuntimeUseCase(vendorRuntimeGateway).invoke(vendorId),
            )
        } catch (exception: Exception) {
            errorMessage = exception.message ?: "Vendor runtime is temporarily unavailable."
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Runtime Dashboard", fontWeight = FontWeight.SemiBold)

        when {
            errorMessage != null -> Text(errorMessage ?: "")
            runtime == null -> Text("Loading vendor runtime...")
            else -> {
                val currentRuntime = runtime ?: return@Column
                AssistChip(
                    onClick = {},
                    label = { Text(if (currentRuntime.readyForOperations) "Ready" else "Needs attention") },
                )
                RuntimeField("Vendor ID", currentRuntime.vendorId)
                RuntimeField("Finance", currentRuntime.financeStatus)
                RuntimeField("Operations", currentRuntime.operationalStatus)
                RuntimeField("Integration", currentRuntime.integrationStatus)
                RuntimeField("Alerts", currentRuntime.alertCount.toString())
            }
        }
    }
}

@Composable
private fun RuntimeField(label: String, value: String?) {
    Column {
        Text(label, fontWeight = FontWeight.SemiBold)
        Text(value?.takeIf { it.isNotBlank() } ?: "—")
    }
}
