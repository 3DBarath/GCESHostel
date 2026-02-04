package com.barath.gceshostel.data.cloud

import com.barath.gceshostel.data.local.SessionManager
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject

class AuthInterceptor @Inject constructor(
    private val sessionManager: SessionManager
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        
        // Skip adding token for public endpoints if needed, but adding it doesn't hurt usually
        // unless the server strictly rejects tokens on public endpoints (unlikely).
        // Check if we have a token
        val token = runBlocking { sessionManager.getToken() }
        
        return if (token != null) {
            val newRequest = originalRequest.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
            chain.proceed(newRequest)
        } else {
            chain.proceed(originalRequest)
        }
    }
}
