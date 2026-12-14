package app.mobiling.client.cart

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun CartCheckoutResultScreen(
    handoffId: String,
    onReturnToCart: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Checkout handoff", fontWeight = FontWeight.Bold)
        Text("The cart was prepared for checkout.")
        Text("Handoff reference: $handoffId")
        Text("Payment and committed order creation remain outside Carting.")
        Button(onClick = onReturnToCart) {
            Text("Return to cart")
        }
    }
}
