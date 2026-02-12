package com.barath.gceshostel.data.repository

import com.barath.common.data.User
import com.barath.common.dto.LoginRequest
import com.barath.common.dto.OnboardingRequest
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.domain.repository.AuthRepository

class AuthRepositoryImpl(
    private val apiService: ApiService,
    private val sessionManager: SessionManager
) : AuthRepository {

    override suspend fun login(
        id: String,
        password: String,
        fcmToken: String?,
        deviceId: String?
    ): Result<Pair<User?, String?>> {

        return com.barath.gceshostel.data.cloud.safeApiCall {
            val request = LoginRequest(id = id, password = password, fcmToken = fcmToken, deviceId = deviceId)
            val response = apiService.login(request = request)

            if (response.success) {
                // Save both access and refresh tokens
                if (response.token != null) {
                    sessionManager.saveToken(response.token!!)
                }
                if (response.refreshToken != null) {
                    sessionManager.saveRefreshToken(response.refreshToken!!)
                }
                Pair(response.user!!, response.token)
            } else if (response.message == "ONBOARDING_REQUIRED") {
                val tempToken = response.token // Extract the temp token from response
                if (tempToken != null) {
                    Pair(null, tempToken)
                } else {
                    throw Exception("Onboarding required but token missing")
                }
            } else {
                throw Exception(response.message ?: "Login Failed")
            }
        }
    }

    override suspend fun completeOnboarding(
        token: String,
        request: OnboardingRequest
    ): Result<Pair<User, String>> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.completeOnboarding(token = "Bearer $token", request = request)
            if (response.success && response.user != null && response.token != null) {
                sessionManager.saveToken(response.token!!)
                // We don't save full user here as it might be incomplete? Actually we should.
                // Original code saved it.
                // sessionManager.saveUser(response.user!!) 
                // But Result return is sufficient? No, side effect needed.
                // Side effects inside safeApiCall are risky if it retries, but safeApiCall doesn't retry.

                // Let's do side effects AFTER check.
                // But safeApiCall block expects return value.
                sessionManager.saveToken(response.token!!)
                sessionManager.saveUser(response.user!!)

                Pair(response.user!!, response.token!!)
            } else {
                throw Exception(response.message ?: "Onboarding failed")
            }
        }
    }

    /**
     * Sync FCM token with backend.
     * Called on app startup to ensure the server has the latest token.
     */
    override suspend fun syncFcmToken(userId: String, fcmToken: String): Result<Unit> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val request = com.barath.common.dto.FcmTokenRequest(userId, fcmToken)
            val response = apiService.updateFcmToken(request)
            // Function returns Unit, verify specific response if needed
            // Assuming updateFcmToken returns something checkable? 
            // It returns ApiResponse<String> usually.
            // If it returns Unit in interface, we assume 200 OK.
            // But checking Common code:
            // fun updateFcmToken(...) : ApiResponse<String>
            if (!response.success) {
                throw Exception(response.message ?: "Failed to sync token")
            }
        }
    }
    
    override suspend fun refreshAccessToken(refreshToken: String): Result<com.barath.common.dto.AuthResponse> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val request = com.barath.common.dto.RefreshTokenRequest(refreshToken)
            val response = apiService.refreshToken(request)
            
            if (response.success) {
                // Save new tokens
                if (response.token != null) {
                    sessionManager.saveToken(response.token!!)
                }
                if (response.refreshToken != null) {
                    sessionManager.saveRefreshToken(response.refreshToken!!)
                }
                response
            } else {
                throw Exception(response.message ?: "Token refresh failed")
            }
        }
    }
    
    override suspend fun getProfile(): Result<User> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.getProfile()
            if (response.success && response.data != null) {
                // Update local session with fresh user data associated with current token
                sessionManager.saveUser(response.data!!)
                response.data!!
            } else {
                throw Exception(response.message ?: "Failed to fetch profile")
            }
        }
    }

    override suspend fun logout(): Result<Unit> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            apiService.logout()
            sessionManager.clearTokens()
            sessionManager.logout()
        }
    }
}