package com.zoneminder.mobile.data

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class AuthRepository(
    private val api: ZmApi,
    private val tokenStore: TokenStore,
) {
    private val refreshMutex = Mutex()
    private var session: StoredSession? = null

    suspend fun restore(): Boolean {
        session = tokenStore.load()
        return session?.accessToken != null && session?.refreshToken != null
    }

    suspend fun login(baseUrl: String, username: String, password: String) {
        val response = api.login(baseUrl, username, password)
        val next = StoredSession(
            baseUrl = baseUrl,
            accessToken = response.accessToken,
            refreshToken = response.refreshToken,
        )
        session = next
        tokenStore.save(next)
        // Persist credentials for silent re-auth after the short-lived refresh token expires.
        tokenStore.saveCredentials(StoredCredentials(username, password))
    }

    suspend fun logout() {
        session = null
        tokenStore.clear()
    }

    suspend fun currentAccessToken(): String? = session?.accessToken

    suspend fun <T> withAuth(baseUrl: String, block: suspend (String) -> T): T {
        val token = validToken(baseUrl) ?: throw IllegalStateException("Not authenticated")
        return runCatching { block(token) }.getOrElse { error ->
            if (error is ApiException && error.status == 401) {
                val refreshed = refresh(baseUrl) ?: throw error
                block(refreshed)
            } else {
                throw error
            }
        }
    }

    private fun isFresh(token: String?): Boolean {
        if (token == null) return false
        val exp = jwtExpiresAtEpochSeconds(token) ?: return false
        return (exp * 1000L) - System.currentTimeMillis() >= 60_000
    }

    private suspend fun validToken(baseUrl: String): String? {
        val current = session
        if (current != null && isFresh(current.accessToken)) return current.accessToken
        return refresh(baseUrl)
    }

    /**
     * Single-flight token refresh: the wall fires many auth'd calls at once, so without this they'd
     * all refresh in parallel and thrash the (rotating) refresh token. After taking the lock we
     * re-check whether another caller already produced a fresh token and reuse it.
     */
    private suspend fun refresh(baseUrl: String): String? = refreshMutex.withLock {
        // Someone may have refreshed while we waited for the lock.
        session?.accessToken?.let { if (isFresh(it)) return@withLock it }

        val current = session
        val refreshed = if (current != null) {
            runCatching {
                val response = api.refresh(baseUrl, current.refreshToken)
                val next = current.copy(
                    baseUrl = baseUrl,
                    accessToken = response.accessToken,
                    refreshToken = response.refreshToken,
                )
                session = next
                tokenStore.save(next)
                next.accessToken
            }.getOrNull()
        } else {
            null
        }
        // Refresh token likely expired (short-lived by design) — silently re-login with stored creds.
        refreshed ?: reauthenticate(baseUrl)
    }

    /** Silent re-login using credentials persisted at last successful login (null if none stored). */
    private suspend fun reauthenticate(baseUrl: String): String? {
        val creds = tokenStore.loadCredentials() ?: return null
        return runCatching {
            login(baseUrl, creds.username, creds.password)
            session?.accessToken
        }.getOrNull()
    }
}
