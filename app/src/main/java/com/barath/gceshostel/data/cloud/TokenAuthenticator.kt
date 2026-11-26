package com.barath.gceshostel.data.cloud

import android.util.Log
import com.barath.common.dto.AuthResponse
import com.barath.common.dto.RefreshTokenRequest
import com.barath.gceshostel.data.local.SessionManager
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Authenticator
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.Route
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

/**
 * Centralized OkHttp Authenticator that automatically intercepts HTTP 401 responses,
 * performs thread-safe token renewal, updates local credentials, and retries the
 * original request seamlessly.
 */
@Singleton
class TokenAuthenticator @Inject constructor(
    private val sessionManager: SessionManager,
    private val serverRegistry: ServerRegistry,
    private val refreshLock: RefreshLock,
    @param:Named("Bare") private val bareClient: OkHttpClient
) : Authenticator {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "type"
        coerceInputValues = true
    }

    override fun authenticate(route: Route?, response: Response): Request? {
        val originalRequest = response.request
        val path = originalRequest.url.encodedPath

        // Never authenticate public or refresh auth endpoints to prevent recursion loops
        if (path.contains("/api/auth/refresh") ||
            path.contains("/api/login") ||
            path.contains("/api/auth/onboarding/complete") ||
            path.contains("/api/auth/forgot-password") ||
            path.contains("/api/auth/reset-password") ||
            path.contains("/api/auth/verify-details")
        ) {
            return null
        }

        // Check if we reached max retries on 401 for this request
        if (responseCount(response) >= 3) {
            Log.w(TAG, "Exceeded 401 retry count for ${originalRequest.url}")
            return null
        }

        val failedAuthHeader = originalRequest.header("Authorization")
        val failedToken = failedAuthHeader?.removePrefix("Bearer ")?.trim()

        // Serialize with AuthRepository refreshes (lifecycle observer, etc.): the server
        // rotates the refresh token on every use, so two concurrent refreshes presenting
        // the same token would get one side a 401 "revoked" -> logout. runBlocking is
        // required: OkHttp Authenticator is a blocking API.
        val result: Request? = runBlocking {
            // Shared mutex (not synchronized{}: suspend calls are illegal in critical
            // sections) — serializes authenticator threads AND AuthRepository refreshes.
            refreshLock.mutex.withLock {
                    val currentToken = sessionManager.getTokenSync()

                    // If another thread already refreshed the token, retry immediately with the fresh token
                    if (!currentToken.isNullOrBlank() && currentToken != failedToken) {
                        Log.d(TAG, "Token already refreshed by concurrent thread. Replaying request.")
                        return@runBlocking originalRequest.newBuilder()
                            .header("Authorization", "Bearer $currentToken")
                            .build()
                    }

                    // Obtain the current refresh token
                    val refreshToken = sessionManager.getRefreshToken()
                    if (refreshToken.isNullOrBlank()) {
                        Log.w(TAG, "No refresh token available. Expiring session.")
                        sessionManager.expireSession()
                        return@runBlocking null
                    }

                    // Call /api/auth/refresh across available server nodes
                    val healthyServers = serverRegistry.getAvailableServers()
                    var refreshResponse: AuthResponse? = null
                    var isPermanentAuthFailure = false

                    for (baseUrlStr in healthyServers) {
                        val refreshUrl = baseUrlStr.trimEnd('/') + "/api/auth/refresh"
                        val requestJson = try {
                            json.encodeToString(RefreshTokenRequest(refreshToken))
                        } catch (e: Exception) {
                            Log.e(TAG, "Failed to serialize RefreshTokenRequest", e)
                            return@runBlocking null
                        }
                        val requestBody = requestJson.toRequestBody("application/json".toMediaType())
                        val refreshHttpRequest = Request.Builder()
                            .url(refreshUrl)
                            .post(requestBody)
                            .build()

                        try {
                            bareClient.newCall(refreshHttpRequest).execute().use { httpRes ->
                                if (httpRes.isSuccessful) {
                                    val bodyStr = httpRes.body?.string()
                                    if (!bodyStr.isNullOrBlank()) {
                                        val auth = json.decodeFromString<AuthResponse>(bodyStr)
                                        if (auth.success && !auth.token.isNullOrBlank()) {
                                            refreshResponse = auth
                                            return@use
                                        }
                                    }
                                } else if (httpRes.code == 401 || httpRes.code == 403) {
                                    Log.w(TAG, "Server returned ${httpRes.code} for refresh token: ${httpRes.message}")
                                    isPermanentAuthFailure = true
                                }
                            }
                            if (refreshResponse != null || isPermanentAuthFailure) break
                        } catch (e: Exception) {
                            Log.w(TAG, "Network error during token refresh against $baseUrlStr: ${e.message}")
                        }
                    }

                    if (refreshResponse != null && !refreshResponse!!.token.isNullOrBlank()) {
                        val newToken = refreshResponse!!.token!!
                        val newRefreshToken = refreshResponse!!.refreshToken

                        sessionManager.saveToken(newToken)
                        if (!newRefreshToken.isNullOrBlank()) {
                            sessionManager.saveRefreshToken(newRefreshToken)
                        }
                        Log.i(TAG, "Session token renewed successfully. Retrying request.")
                        return@runBlocking originalRequest.newBuilder()
                            .header("Authorization", "Bearer $newToken")
                            .build()
                    }

                    if (isPermanentAuthFailure) {
                        Log.w(TAG, "Refresh token rejected permanently by backend. Expiring session.")
                        sessionManager.expireSession()
                    } else {
                        Log.w(TAG, "Token refresh failed due to transient network/server error. Preserving session.")
                    }

                    return@runBlocking null
            }
        }
        return result
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }

    companion object {
        private const val TAG = "TokenAuthenticator"
    }
}
