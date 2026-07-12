package app.mobiling.client.data.cart

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.cartDataStore by preferencesDataStore(name = "cart")

interface CartTokenStore {
    suspend fun read(): String?
    suspend fun write(token: String)
    suspend fun clear()
}

class DataStoreCartTokenStore(private val context: Context) : CartTokenStore {
    private val tokenKey = stringPreferencesKey("cartToken")

    override suspend fun read(): String? =
        context.cartDataStore.data.first()[tokenKey]?.trim()?.takeIf { it.isNotEmpty() }

    override suspend fun write(token: String) {
        val normalized = token.trim()
        if (normalized.isEmpty()) {
            clear()
            return
        }
        context.cartDataStore.edit { preferences -> preferences[tokenKey] = normalized }
    }

    override suspend fun clear() {
        context.cartDataStore.edit { preferences -> preferences.remove(tokenKey) }
    }
}
