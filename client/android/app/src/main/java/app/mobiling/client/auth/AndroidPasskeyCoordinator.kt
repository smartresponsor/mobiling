package app.mobiling.client.auth

import android.content.Context
import androidx.credentials.CreatePublicKeyCredentialRequest
import androidx.credentials.CreatePublicKeyCredentialResponse
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetPublicKeyCredentialOption
import androidx.credentials.PublicKeyCredential
import app.mobiling.client.contract.auth.session.AccessAuthSessionPayload
import app.mobiling.client.data.auth.session.AccessAuthSessionGateway

interface AccessPasskeyCoordinator {
    suspend fun signIn(): AccessAuthSessionPayload
    suspend fun register(name: String)
}

class AndroidPasskeyCoordinator(
    private val context: Context,
    private val gateway: AccessAuthSessionGateway,
) : AccessPasskeyCoordinator {
    private val credentialManager = CredentialManager.create(context)

    override suspend fun signIn(): AccessAuthSessionPayload {
        val optionsJson = gateway.requestPasskeyAuthenticationOptions()
        val response = credentialManager.getCredential(
            context = context,
            request = GetCredentialRequest(listOf(GetPublicKeyCredentialOption(optionsJson))),
        )
        val credential = response.credential as? PublicKeyCredential
            ?: throw IllegalStateException("Credential Manager did not return a public-key credential.")

        return gateway.completePasskeyAuthentication(credential.authenticationResponseJson)
    }

    override suspend fun register(name: String) {
        val optionsJson = gateway.requestPasskeyRegistrationOptions()
        val response = credentialManager.createCredential(
            context = context,
            request = CreatePublicKeyCredentialRequest(optionsJson),
        ) as? CreatePublicKeyCredentialResponse
            ?: throw IllegalStateException("Credential Manager did not return a passkey registration response.")

        gateway.completePasskeyRegistration(name, response.registrationResponseJson)
    }
}
