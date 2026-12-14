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
import androidx.compose.ui.platform.testTag
import app.mobiling.client.auth.safeAccessMessage
import app.mobiling.client.contract.auth.session.AccessAuthSessionPayload
import app.mobiling.client.contract.auth.session.AccessConfirmVerificationRequest
import kotlinx.coroutines.launch

@Composable
fun VerificationRequiredScreen(
    onBack: () -> Unit,
    onUseDifferentAccess: () -> Unit,
    onConfirmVerification: suspend (AccessConfirmVerificationRequest) -> AccessAuthSessionPayload? = { null },
    onResendVerification: suspend () -> AccessAuthSessionPayload? = { null },
    onAccessSession: (AccessAuthSessionPayload) -> Unit = {},
) {
    var code by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    val coroutineScope = rememberCoroutineScope()

    AccessFlowShell(
        title = "Verification required",
        subtitle = "Enter the verification code sent to your email address.",
        primaryActionLabel = "Verify access",
        secondaryActionLabel = "Resend code",
        onPrimaryAction = {
            coroutineScope.launch {
                status = null
                try {
                    val payload = onConfirmVerification(AccessConfirmVerificationRequest(code.trim()))
                    if (payload == null) status = AccessUnavailableMessage else onAccessSession(payload)
                } catch (exception: Exception) {
                    status = exception.safeAccessMessage("Verification could not be completed.")
                }
            }
        },
        onSecondaryAction = {
            coroutineScope.launch {
                status = null
                try {
                    val payload = onResendVerification()
                    if (payload == null) status = AccessUnavailableMessage else {
                        onAccessSession(payload)
                        status = "A new verification code was sent."
                    }
                } catch (exception: Exception) {
                    status = exception.safeAccessMessage("Verification code could not be resent.")
                }
            }
        },
        onBack = onBack,
        status = status,
    ) {
        OutlinedTextField(
            value = code,
            onValueChange = { code = it },
            modifier = Modifier.fillMaxWidth().testTag("auth.verification.code"),
            label = { Text("Verification code") },
            singleLine = true,
        )

        androidx.compose.material3.TextButton(onClick = onBack) { Text("Return to sign in") }
        androidx.compose.material3.TextButton(onClick = onUseDifferentAccess) { Text("Use different access") }
    }
}
