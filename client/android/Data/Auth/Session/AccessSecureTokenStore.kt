package app.mobiling.client.data.auth.session

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class AccessStoredTokenState(
    val status: String?,
    val accessToken: String?,
    val refreshToken: String?,
    val expiresAt: String?,
    val pendingToken: String?,
)

interface AccessTokenStore {
    fun read(): AccessStoredTokenState
    fun write(state: AccessStoredTokenState)
    fun clear()
}

class AccessSecureTokenStore(context: Context) : AccessTokenStore {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun read(): AccessStoredTokenState = AccessStoredTokenState(
        status = decrypt(preferences.getString(KEY_STATUS, null)),
        accessToken = decrypt(preferences.getString(KEY_ACCESS, null)),
        refreshToken = decrypt(preferences.getString(KEY_REFRESH, null)),
        expiresAt = decrypt(preferences.getString(KEY_EXPIRES, null)),
        pendingToken = decrypt(preferences.getString(KEY_PENDING, null)),
    )

    override fun write(state: AccessStoredTokenState) {
        preferences.edit()
            .putString(KEY_STATUS, encrypt(state.status))
            .putString(KEY_ACCESS, encrypt(state.accessToken))
            .putString(KEY_REFRESH, encrypt(state.refreshToken))
            .putString(KEY_EXPIRES, encrypt(state.expiresAt))
            .putString(KEY_PENDING, encrypt(state.pendingToken))
            .apply()
    }

    override fun clear() {
        preferences.edit().clear().apply()
    }

    private fun encrypt(value: String?): String? {
        if (value.isNullOrBlank()) return null
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String?): String? {
        if (encoded.isNullOrBlank()) return null
        return runCatching {
            val bytes = Base64.decode(encoded, Base64.NO_WRAP)
            val iv = bytes.copyOfRange(0, GCM_IV_BYTES)
            val encrypted = bytes.copyOfRange(GCM_IV_BYTES, bytes.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        }.getOrNull()
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null)
        if (existing is SecretKey) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val PREFERENCES_NAME = "access_secure_tokens"
        const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        const val KEY_ALIAS = "mobiling.access.tokens.v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_IV_BYTES = 12
        const val GCM_TAG_BITS = 128
        const val KEY_STATUS = "status"
        const val KEY_ACCESS = "access"
        const val KEY_REFRESH = "refresh"
        const val KEY_EXPIRES = "expires"
        const val KEY_PENDING = "pending"
    }
}
