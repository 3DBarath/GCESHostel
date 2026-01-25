package com.barath.gceshostel.data.usecase

import com.barath.common.dto.TokenRequest
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.data.local.SessionManager
import javax.inject.Inject

class UpdateTokenUseCase @Inject constructor(
    private val apiService: ApiService,
    private val sessionManager: SessionManager
) {
    suspend operator fun invoke(
        id: String,
        tokenName: String,
        isToken: Boolean,
        isAlwaysToken: Boolean
    ): Result<String> {
        return try {
            val response = apiService.updateToken(
                TokenRequest(id, tokenName, isToken, isAlwaysToken)
            )
            if (response.success) {
                sessionManager.updateTokenSubscription(tokenName, isToken, isAlwaysToken)
                Result.success(response.message)
            } else {
                Result.failure(Exception(response.message))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}