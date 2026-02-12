package com.barath.gceshostel.domain.repository

import com.barath.common.data.User

interface AuthRepository {
    abstract suspend fun login(id: String, password: String, fcmToken: String?, deviceId: String?): Result<Pair<User?, String?>>
    abstract suspend fun completeOnboarding(token: String, request: com.barath.common.dto.OnboardingRequest): Result<Pair<com.barath.common.data.User, String>>
    abstract suspend fun syncFcmToken(userId: String, fcmToken: String): Result<Unit>
    abstract suspend fun refreshAccessToken(refreshToken: String): Result<com.barath.common.dto.AuthResponse>
    abstract suspend fun getProfile(): Result<User>
    abstract suspend fun logout(): Result<Unit>
}