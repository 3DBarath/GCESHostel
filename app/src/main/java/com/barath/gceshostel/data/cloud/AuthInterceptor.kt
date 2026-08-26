package com.barath.gceshostel.data.cloud

import com.barath.gceshostel.data.local.SessionManager
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject

class AuthInterceptor @Inject constructor(
    private val sessionManager: SessionManager
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()

        // If request already has an explicit Authorization header (e.g. temporary onboarding token), preserve it
        if (originalRequest.header("Authorization") != null) {
            return chain.proceed(originalRequest)
        }

        val token = sessionManager.getTokenSync()

        val isPublicPath = originalRequest.url.encodedPath.contains("/api/auth/refresh") ||
                originalRequest.url.encodedPath.contains("/api/login") ||
                originalRequest.url.encodedPath.contains("/api/auth/onboarding/complete") ||
                originalRequest.url.encodedPath.contains("/api/auth/forgot-password") ||
                originalRequest.url.encodedPath.contains("/api/auth/reset-password")

        return if (token != null && !isPublicPath) {
            val newRequest = originalRequest.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
            chain.proceed(newRequest)
        } else {
            chain.proceed(originalRequest)
        }
    }

}
