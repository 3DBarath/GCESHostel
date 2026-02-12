package com.barath.gceshostel.data.cloud

import android.content.Intent
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.domain.repository.AuthRepository
import dagger.Lazy
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Interceptor
import okhttp3.Response
import org.json.JSONObject
import javax.inject.Inject

class AuthInterceptor @Inject constructor(
    private val sessionManager: SessionManager,
    private val localBroadcastManager: LocalBroadcastManager,
    private val authRepository: Lazy<AuthRepository> // Use Lazy to break dependency cycle
) : Interceptor {

    // Mutex to prevent concurrent refresh attempts
    private val refreshMutex = Mutex()

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()

        // Check if we have a token
        val token = runBlocking { sessionManager.getToken() }

        val response = if (token != null && !originalRequest.url.encodedPath.contains("/api/auth/refresh")) {
            val newRequest = originalRequest.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
            chain.proceed(newRequest)
        } else {
            chain.proceed(originalRequest)
        }

        // Handle 401 Unauthorized OR 403 Forbidden (Server sometimes sends 403 for expired tokens)
        if (response.code == 401 || response.code == 403) {
            // 1. Loop Guard: If we already retried this request, don't try again.
            // This prevents infinite loops if the user is genuinely unauthorized (Real 403).
            if (originalRequest.header("X-Auth-Retry") != null) {
                return response
            }

            // Don't retry refresh endpoint itself
            if (originalRequest.url.encodedPath.contains("/api/auth/refresh")) {
                return response
            }

            try {
                // Check for SESSION_REVOKED first
                val responseBody = response.peekBody(Long.MAX_VALUE).string()
                val jsonResponse = JSONObject(responseBody)

                if (jsonResponse.optString("code") == "SESSION_REVOKED") {
                    // Clear session data
                    runBlocking {
                        sessionManager.logout()
                    }

                    // Broadcast session revocation
                    val intent = Intent("SESSION_REVOKED")
                    intent.putExtra(
                        "message", jsonResponse.optString(
                            "message",
                            "You have been logged out because your account was accessed on another device"
                        )
                    )
                    localBroadcastManager.sendBroadcast(intent)
                    return response
                }
            } catch (e: Exception) {
                // Continue with refresh attempt
            }

            // Try to refresh token
            val refreshToken = runBlocking { sessionManager.getRefreshToken() }

            if (refreshToken != null) {
                // Use mutex to prevent concurrent refresh calls
                val refreshResult = runBlocking {
                    refreshMutex.withLock {
                        // Check if token was already refreshed by another thread
                        val currentToken = sessionManager.getToken()
                        if (currentToken != token) {
                            // Token was already refreshed, retry with new token
                            return@withLock Result.success(Unit)
                        }

                        // Attempt refresh
                        authRepository.get().refreshAccessToken(refreshToken)
                    }
                }

                refreshResult.onSuccess {
                    // Close the old response
                    response.close()

                    // Retry original request with new token AND Loop Guard header
                    val newToken = runBlocking { sessionManager.getToken() }
                    val newRequest = originalRequest.newBuilder()
                        .header("Authorization", "Bearer $newToken")
                        .header("X-Auth-Retry", "1") // Mark as retried
                        .build()
                    return chain.proceed(newRequest)
                }.onFailure {
                    // Refresh failed - logout
                    runBlocking {
                        sessionManager.logout()
                    }
                    broadcastSessionRevoked()
                }
            } else {
                // No refresh token - logout
                runBlocking {
                    sessionManager.logout()
                }
                broadcastSessionRevoked()
            }
        }

        return response
    }

    private fun broadcastSessionRevoked() {
        val intent = Intent("SESSION_REVOKED")
        intent.putExtra("message", "Your session has expired. Please login again.")
        localBroadcastManager.sendBroadcast(intent)
    }
}
