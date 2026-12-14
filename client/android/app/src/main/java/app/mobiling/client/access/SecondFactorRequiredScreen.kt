package app.mobiling.client.access

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.mobiling.client.contract.auth.session.AccessAuthSessionPayload
import app.mobiling.client.contract.auth.session.AccessVerifySecondFactorRequest
import kotlinx.coroutines.launch

@Composable
fun SecondFactorRequiredScreen(
    onBack: () -> Unit,
    onUseDifferentAccess: () -> Unit,
    onChallengeSecondFactor: suspend () -> AccessAuthSessionPayload? = { null },
    onVerifySecondFactor: suspend (AccessVerifySecondFactorRequest) -> AccessAuthSessionPayload? = { null },
    onAccessSession: (AccessAuthSessionPayload) -> Unit = {},
) {
    var code by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    val coroutineScope = rememberCoroutineScope()

    AccessFlowShell(
        title = "Second factor required",
        subtitle = "Enter your authenticator or recovery code to finish signing in.",
        primaryActionLabel = "Verify code",
        secondaryActionLabel = "Refresh challenge",
        onPrimaryAction = {
            coroutineScope.launch {
                status = null
                try {
                    val payload = onVerifySecondFactor(AccessVerifySecondFactorRequest(code.trim()))
                    if (payload == null) status = AccessUnavailableMessage else onAccessSession(payload)
                } catch (_: Exception) {
                    status = "Second-factor verification could not be completed."
                }
            }
        },
        onSecondaryAction = {
            coroutineScope.launch {
                status = null
                try {
                    val payload = onChallengeSecondFactor()
                    if (payload == null) status = AccessUnavailableMessage else {
                        onAccessSession(payload)
                        status = "Second-factor challenge is ready."
                    }
                } catch (_: Exception) {
                    status = "Second-factor challenge could not be refreshed."
                }
            }
        },
        onBack = onBack,
        status = status,
    ) {
        OutlinedTextField(
            value = code,
            onValueChange = { code = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Authenticator or recovery code") },
            singleLine = true,
        )
        Text("The pending sign-in is stored securely on this device.")
        androidx.compose.material3.TextButton(onClick = onBack) { Text("Return to sign in") }
        androidx.compose.material3.TextButton(onClick = onUseDifferentAccess) { Text("Use different access") }
    }
}
