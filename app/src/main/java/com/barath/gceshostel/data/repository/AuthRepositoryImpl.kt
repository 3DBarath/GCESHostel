package com.barath.gceshostel.data.repository

import android.util.Log.e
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

        try {
            val request = LoginRequest(id = id, password = password, fcmToken = fcmToken, deviceId = deviceId)
            val response = apiService.login(request = request)

            if (response.success) {
                return Result.success(Pair(response.user!!, response.token))
            } else if (response.message == "ONBOARDING_REQUIRED") {
                val tempToken = response.token // Extract the temp token from response

                if (tempToken != null) {
                    return Result.success(Pair(null, tempToken))
                }
            }

            return Result.failure(IllegalArgumentException(response.message ?: "Login Failed"))

        } catch (e: Exception) {
            e("Login", e.message.toString())
            return Result.failure(IllegalArgumentException("Login Exception: ${e.message}"))
        }
    }

    override suspend fun completeOnboarding(
        token: String,
        request: OnboardingRequest
    ): Result<Pair<User, String>> {
        return try {
            val response = apiService.completeOnboarding(token = "Bearer $token", request = request)
            if (response.success && response.user != null && response.token != null) {
                sessionManager.saveToken(response.token!!)
                sessionManager.saveUser(response.user!!)

                Result.success(Pair(response.user!!, response.token!!))
            } else {
                Result.failure(IllegalArgumentException(response.message ?: "Onboarding failed"))
            }
        } catch (e: Exception) {
            e("Onboarding", e.message.toString())
            Result.failure(e)
        }
    }

    /**
     * Sync FCM token with backend.
     * Called on app startup to ensure the server has the latest token.
     */
    override suspend fun syncFcmToken(userId: String, fcmToken: String): Result<Unit> {
        return try {
            val request = com.barath.common.dto.FcmTokenRequest(userId, fcmToken)
            apiService.updateFcmToken(request)
            Result.success(Unit)
        } catch (e: Exception) {
            e("AuthRepository", "Failed to sync FCM token: ${e.message}")
            Result.failure(e)
        }
    }
}