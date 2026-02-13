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

        // Handle 401 Unauthorized
        if (response.code == 401) { //TODO also check for 403 if any issues come   if (response.code == 401 || response.code == 403) {
            try {
                // 1. Loop Guard: If we already retried this request, don't try again.
                if (originalRequest.header("X-Auth-Retry") != null) {
                    return response
                }

                // Don't retry refresh endpoint itself
                if (originalRequest.url.encodedPath.contains("/api/auth/refresh")) {
                    return response
                }

                val responseBody = response.peekBody(Long.MAX_VALUE).string()
                val jsonResponse = JSONObject(responseBody)

                // 2. Check specific error codes
                val errorCode = jsonResponse.optString("code")

                if (errorCode == "SESSION_REVOKED") {
                    // User's session was revoked on another device - logout
                    runBlocking {
                        sessionManager.logout()
                    }
                    val intent = Intent("SESSION_REVOKED")
                    intent.putExtra(
                        "message",
                        jsonResponse.optString(
                            "message",
                            "You have been logged out because your account was accessed on another device"
                        )
                    )
                    localBroadcastManager.sendBroadcast(intent)
                    return response
                }

                // If TOKEN_EXPIRED or code is null (legacy/default), proceed with refresh
                if (errorCode == "TOKEN_EXPIRED" || errorCode.isEmpty() || errorCode == "null") {
                    // Token expired - try to refresh
                    val refreshToken = runBlocking { sessionManager.getRefreshToken() }

                    if (refreshToken != null) {
                        val refreshResult = runBlocking {
                            refreshMutex.withLock {
                                // Check if another thread already refreshed
                                val currentToken = sessionManager.getToken()
                                if (currentToken != token) {
                                    // Already refreshed by another thread, retry request
                                    return@withLock true
                                }

                                // Perform the refresh
                                try {
                                    val refreshResponse = authRepository.get().refreshAccessToken(refreshToken)
                                    refreshResponse.isSuccess
                                } catch (e: Exception) {
                                    false
                                }
                            }
                        }

                        if (refreshResult) {
                            // Retry the original request with new token
                            val newToken = runBlocking { sessionManager.getToken() }
                            if (newToken != null) {
                                // Close the old response
                                response.close()

                                val newRequest = originalRequest.newBuilder()
                                    .header("Authorization", "Bearer $newToken")
                                    .header("X-Auth-Retry", "1")
                                    .build()
                                return chain.proceed(newRequest)
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                // Fallback or JSON parse error
            }

            // Fallback to logout if refresh logic fails or conditions aren't met, but it's still 401
            // implicitly handled by returning the 401 response, client UI might handle it, or
            // we can enforce logout here if strict.
            // The user request had: "Fall back to log out if refresh failed"
            runBlocking { sessionManager.logout() }
            broadcastSessionRevoked()
        }

        return response
    }

    private fun broadcastSessionRevoked() {
        val intent = Intent("SESSION_REVOKED")
        intent.putExtra("message", "Your session has expired. Please login again.")
        localBroadcastManager.sendBroadcast(intent)
    }
}
