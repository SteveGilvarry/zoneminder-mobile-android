package com.zoneminder.mobile.data

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class StoredSession(
    val baseUrl: String,
    val accessToken: String,
    val refreshToken: String,
)

/**
 * Credentials persisted on-device so the app can silently re-authenticate when the (deliberately
 * short-lived) refresh token expires — the backend is a stateless REST API and keeps no sessions.
 */
data class StoredCredentials(
    val username: String,
    val password: String,
)

interface TokenStore {
    suspend fun load(): StoredSession?
    suspend fun save(session: StoredSession)
    suspend fun clear()
    suspend fun saveCredentials(credentials: StoredCredentials)
    suspend fun loadCredentials(): StoredCredentials?
}

class EncryptedPrefsTokenStore(context: Context) : TokenStore {
    private val appContext = context.applicationContext

    override suspend fun load(): StoredSession? = withContext(Dispatchers.IO) {
        val prefs = prefs()
        val baseUrl = prefs.getString("base_url", null) ?: return@withContext null
        val access = prefs.getString("access_token", null) ?: return@withContext null
        val refresh = prefs.getString("refresh_token", null) ?: return@withContext null
        StoredSession(baseUrl, access, refresh)
    }

    override suspend fun save(session: StoredSession) = withContext(Dispatchers.IO) {
        prefs().edit()
            .putString("base_url", session.baseUrl)
            .putString("access_token", session.accessToken)
            .putString("refresh_token", session.refreshToken)
            .apply()
    }

    override suspend fun saveCredentials(credentials: StoredCredentials) = withContext(Dispatchers.IO) {
        prefs().edit()
            .putString("cred_username", credentials.username)
            .putString("cred_password", credentials.password)
            .apply()
    }

    override suspend fun loadCredentials(): StoredCredentials? = withContext(Dispatchers.IO) {
        val prefs = prefs()
        val user = prefs.getString("cred_username", null) ?: return@withContext null
        val pass = prefs.getString("cred_password", null) ?: return@withContext null
        StoredCredentials(user, pass)
    }

    override suspend fun clear() = withContext(Dispatchers.IO) {
        // Clears tokens *and* stored credentials (full sign-out).
        prefs().edit().clear().apply()
    }

    private fun prefs() = EncryptedSharedPreferences.create(
        appContext,
        "zm_secure_session",
        MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )
}
