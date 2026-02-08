package com.barath.gceshostel.data.cloud

import android.content.Intent
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.barath.gceshostel.data.local.SessionManager
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response
import org.json.JSONObject
import javax.inject.Inject

class AuthInterceptor @Inject constructor(
    private val sessionManager: SessionManager,
    private val localBroadcastManager: LocalBroadcastManager
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        
        // Skip adding token for public endpoints if needed, but adding it doesn't hurt usually
        // unless the server strictly rejects tokens on public endpoints (unlikely).
        // Check if we have a token
        val token = runBlocking { sessionManager.getToken() }
        
        val response = if (token != null) {
            val newRequest = originalRequest.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
            chain.proceed(newRequest)
        } else {
            chain.proceed(originalRequest)
        }
        
        // Check for SESSION_REVOKED response
        if (response.code == 401) {
            try {
                // Clone response body to avoid consuming it
                val responseBody = response.peekBody(Long.MAX_VALUE).string()
                val jsonResponse = JSONObject(responseBody)
                
                if (jsonResponse.optString("code") == "SESSION_REVOKED") {
                    // Clear session data
                    runBlocking {
                        sessionManager.logout()
                    }
                    
                    // Broadcast session revocation to trigger navigation
                    val intent = Intent("SESSION_REVOKED")
                    intent.putExtra("message", jsonResponse.optString("message", "You have been logged out because your account was accessed on another device"))
                    localBroadcastManager.sendBroadcast(intent)
                }
            } catch (e: Exception) {
                // If parsing fails, just return the original response
                e.printStackTrace()
            }
        }
        
        return response
    }
}
