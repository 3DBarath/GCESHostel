package com.barath.gceshostel.domain.usecase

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
        tokenId: Long,
        isToken: Boolean,
        isAlwaysToken: Boolean
    ): Result<String> {
        return try {
            val response = apiService.updateToken(
                TokenRequest(
                    id = id,
                    tokenName = tokenName,
                    tokenId = tokenId,
                    isToken = isToken,
                    isAlwaysToken = isAlwaysToken
                )
            )
            if (response.success) {
                sessionManager.updateTokenSubscription(
                    tokenId = tokenId.toString(),
                    isTaken = isToken,
                    isAlways = isAlwaysToken
                )
                Result.success(response.message)
            } else {
                Result.failure(Exception(response.message))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}