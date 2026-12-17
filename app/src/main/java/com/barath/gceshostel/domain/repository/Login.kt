package com.barath.gceshostel.domain.repository

import com.barath.common.data.User

interface AuthRepository {
    suspend fun login(identifier: String, password: String, fcmToken: String?, deviceId: String?): Result<Pair<User?, String?>>
    suspend fun completeOnboarding(
        token: String,
        request: com.barath.common.dto.OnboardingRequest
    ): Result<Pair<User, String>>
    suspend fun onboardingForm(token: String): Result<com.barath.common.dto.OnboardingForm>

    suspend fun syncFcmToken(userId: String, fcmToken: String): Result<Unit>
    suspend fun refreshAccessToken(): Result<com.barath.common.dto.AuthResponse>
    suspend fun getProfile(forceRefresh: Boolean = false): Result<User>
    suspend fun logout(): Result<Unit>
    
    suspend fun forgotPassword(email: String): Result<String>
    suspend fun resetPassword(token: String, newPassword: String): Result<String>
    suspend fun getSystemStatus(): Result<com.barath.common.dto.SystemStatusResponse>
    suspend fun getMyAuditLogs(): Result<List<com.barath.common.dto.AdminLogEntryDTO>>
    suspend fun clearMyAuditLog(logId: Long): Result<String>
}