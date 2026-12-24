package com.gitpulse.app.core.auth

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

private val Context.authDataStore: DataStore<Preferences> by preferencesDataStore(name = "gitpulse_auth")

@Singleton
class AuthTokenStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val crypto: TokenCrypto
) {
    private val tokenKey = stringPreferencesKey("encrypted_access_token")
    private val customClientIdKey = stringPreferencesKey("custom_oauth_client_id")
    private val encryptedClientSecretKey = stringPreferencesKey("encrypted_oauth_client_secret")
    private val cachedToken = AtomicReference<String?>(null)

    val tokenFlow: Flow<String?> = context.authDataStore.data.map { prefs ->
        val decrypted = prefs[tokenKey]?.let { crypto.decrypt(it) }
        cachedToken.set(decrypted)
        decrypted
    }

    val customClientIdFlow: Flow<String> = context.authDataStore.data.map { prefs ->
        prefs[customClientIdKey].orEmpty()
    }

    val customClientSecretFlow: Flow<String> = context.authDataStore.data.map { prefs ->
        prefs[encryptedClientSecretKey]?.let { crypto.decrypt(it) }.orEmpty()
    }

    fun getTokenBlocking(): String? = cachedToken.get()

    suspend fun loadToken(): String? {
        val token = tokenFlow.first()
        cachedToken.set(token)
        return token
    }

    suspend fun saveToken(token: String) {
        val clean = token.trim()
        cachedToken.set(clean)
        context.authDataStore.edit { prefs ->
            prefs[tokenKey] = crypto.encrypt(clean)
        }
    }

    suspend fun clearToken() {
        cachedToken.set(null)
        context.authDataStore.edit { prefs ->
            prefs.remove(tokenKey)
        }
    }

    suspend fun saveCustomClientId(clientId: String) {
        context.authDataStore.edit { prefs ->
            prefs[customClientIdKey] = clientId.trim()
        }
    }

    suspend fun saveCustomClientSecret(clientSecret: String) {
        val clean = clientSecret.trim()
        context.authDataStore.edit { prefs ->
            if (clean.isBlank()) {
                prefs.remove(encryptedClientSecretKey)
            } else {
                prefs[encryptedClientSecretKey] = crypto.encrypt(clean)
            }
        }
    }
}
