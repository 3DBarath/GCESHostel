package com.barath.gceshostel.data.cloud

import android.content.Intent
import android.util.Log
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
    private val authRepository: Lazy<AuthRepository>
) : Interceptor {


    private val refreshMutex = Mutex()

    private data class RefreshAttempt(
        val timestamp: Long,
        val result: Result<com.barath.common.dto.AuthResponse>
    )

    private val lastAttempt = java.util.concurrent.atomic.AtomicReference<RefreshAttempt?>(null)
    private val FAILURE_COOLDOWN_MS = 5000L

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()


        val token = runBlocking { sessionManager.getToken() }

        val isPublicPath = originalRequest.url.encodedPath.contains("/api/auth/refresh") ||
                originalRequest.url.encodedPath.contains("/api/login")

        val response = if (token != null && !isPublicPath) {
            val newRequest = originalRequest.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
            chain.proceed(newRequest)
        } else {
            chain.proceed(originalRequest)
        }


        if (response.code == 401) {
            // Don't retry refresh calls, login calls, or already-retried requests
            if (originalRequest.header("X-Auth-Retry") != null ||
                originalRequest.url.encodedPath.contains("/api/auth/refresh") ||
                originalRequest.url.encodedPath.contains("/api/login")
            ) {
                return response
            }

            try {
                val responseBody = response.peekBody(Long.MAX_VALUE).string()
                val jsonResponse = JSONObject(responseBody)
                val errorCode = jsonResponse.optString("code", "")

                if (errorCode == "SESSION_REVOKED") {
                    Log.w("AuthInterceptor", "SESSION_REVOKED: Forced logout triggered by server for user. Message: ${jsonResponse.optString("message")}")
                    runBlocking { sessionManager.logout() }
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

                // Any 401 (except explicit SESSION_REVOKED) should attempt a silent token refresh
                if (errorCode != "SESSION_REVOKED") {
                    val refreshToken = runBlocking { sessionManager.getRefreshToken() }

                    if (refreshToken != null) {
                        Log.d("AuthInterceptor", "Attempting silent token refresh...")
                        val refreshResult = runBlocking {
                            refreshMutex.withLock {
                                // Another coroutine may have already refreshed the token
                                val currentToken = sessionManager.getToken()
                                if (currentToken != token) {
                                    Log.d(
                                        "AuthInterceptor",
                                        "Token already refreshed by another request. Retrying with new token."
                                    )
                                    return@withLock Result.success(com.barath.common.dto.AuthResponse(success = true))
                                }

                                // 2. Check for recent memoized failure (Fail-Fast case)
                                val last = lastAttempt.get()
                                if (last != null && last.result.isFailure &&
                                    System.currentTimeMillis() - last.timestamp < FAILURE_COOLDOWN_MS
                                ) {
                                    Log.w(
                                        "AuthInterceptor",
                                        "Bailing out early! A recent refresh attempt failed. Cooldown active."
                                    )
                                    return@withLock last.result
                                }

                                // 3. Execute actual refresh and update memoization state
                                val result = authRepository.get().refreshAccessToken(refreshToken)
                                if (result.isSuccess) {
                                    lastAttempt.set(null) // Clear failure state on success
                                } else {
                                    lastAttempt.set(RefreshAttempt(System.currentTimeMillis(), result))
                                }
                                result
                            }
                        }

                        if (refreshResult.isSuccess) {
                            val newToken = runBlocking { sessionManager.getToken() }
                            if (newToken != null) {
                                Log.i("AuthInterceptor", "Token refresh successful. Retrying original request.")
                                response.close()
                                val newRequest = originalRequest.newBuilder()
                                    .header("Authorization", "Bearer $newToken")
                                    .header("X-Auth-Retry", "1")
                                    .build()
                                return chain.proceed(newRequest)
                            }
                        } else {
                            val exception = refreshResult.exceptionOrNull()
                            val code = (exception as? ApiException)?.code ?: 0

                            Log.e(
                                "AuthInterceptor",
                                "Token refresh failed with exception: ${exception?.message} (Code: $code)"
                            )

                            // ONLY logout on explicit Auth errors (401/403)
                            if (code == 401 || code == 403) {
                                Log.w(
                                    "AuthInterceptor",
                                    "Refresh token invalid or expired (Code $code). Forcing logout."
                                )
                                runBlocking { sessionManager.logout() }
                                broadcastSessionRevoked()
                                return response
                            } else {
                                // For 5xx or Network errors, DO NOT logout. 
                                // Just return the original 401 or the actual error response.
                                Log.w(
                                    "AuthInterceptor",
                                    "Server/Network error during refresh ($code). Preserving session. Bubbling up error."
                                )
                                return response
                            }
                        }
                    }

                    // Refresh token missing → force logout
                    Log.w("AuthInterceptor", "Refresh token missing. Forcing logout.")
                    runBlocking { sessionManager.logout() }
                    broadcastSessionRevoked()
                    return response
                }

            } catch (e: Exception) {
                // Parsing the 401 body failed - the server may have returned a
                // non-JSON body (e.g. a proxy/CDN error page, maintenance HTML).
                // Do NOT logout here — we have no confirmed auth signal.
                // Just return the original 401 and let the UI handle the error.
                Log.w("AuthInterceptor", "Failed to parse 401 response body. Returning original response without logout. Error: ${e.message}")
                com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().log("AuthInterceptor: Failed to parse 401 response body: ${e.message}")
                com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().recordException(e)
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
