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

    private suspend fun validToken(baseUrl: String): String? {
        val current = session ?: return null
        val exp = jwtExpiresAtEpochSeconds(current.accessToken)
        val due = exp == null || (exp * 1000L) - System.currentTimeMillis() < 60_000
        return if (due) refresh(baseUrl) else current.accessToken
    }

    private suspend fun refresh(baseUrl: String): String? = refreshMutex.withLock {
        val current = session ?: return null
        val response = api.refresh(baseUrl, current.refreshToken)
        val next = current.copy(
            baseUrl = baseUrl,
            accessToken = response.accessToken,
            refreshToken = response.refreshToken,
        )
        session = next
        tokenStore.save(next)
        next.accessToken
    }
}
