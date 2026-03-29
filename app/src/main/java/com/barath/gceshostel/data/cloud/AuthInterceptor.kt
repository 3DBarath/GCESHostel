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
    private val authRepository: Lazy<AuthRepository>
) : Interceptor {


    private val refreshMutex = Mutex()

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
                        val refreshResult = runBlocking {
                            refreshMutex.withLock {
                                // Another coroutine may have already refreshed the token
                                val currentToken = sessionManager.getToken()
                                if (currentToken != token) return@withLock true

                                try {
                                    val refreshResponse = authRepository.get().refreshAccessToken(refreshToken)
                                    refreshResponse.isSuccess
                                } catch (e: Exception) {
                                    false // Refresh call itself failed → will logout below
                                }
                            }
                        }

                        if (refreshResult) {
                            val newToken = runBlocking { sessionManager.getToken() }
                            if (newToken != null) {
                                response.close()
                                val newRequest = originalRequest.newBuilder()
                                    .header("Authorization", "Bearer $newToken")
                                    .header("X-Auth-Retry", "1")
                                    .build()
                                return chain.proceed(newRequest)
                            }
                        }
                    }

                    // Refresh token missing or refresh failed → force logout
                    runBlocking { sessionManager.logout() }
                    broadcastSessionRevoked()
                    return response
                }

            } catch (e: Exception) {
                // Parsing the 401 body failed — force logout to be safe
                runBlocking { sessionManager.logout() }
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
