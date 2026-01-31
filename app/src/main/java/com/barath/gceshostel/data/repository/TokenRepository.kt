package com.barath.gceshostel.data.repository

import com.barath.common.dto.TokenItemDTO
import com.barath.gceshostel.data.cloud.ApiService
import javax.inject.Inject

class TokenRepository @Inject constructor(
    private val apiService: ApiService
) {
    suspend fun getAvailableTokens(date: String): Result<List<TokenItemDTO>> {
        return try {
            val response = apiService.getAvailableTokens(date)
            if (response.success && response.data != null) {
                Result.success(response.data!!.tokens)
            } else {
                Result.failure(Exception(response.message))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getWeeklyTokens(): Result<List<TokenItemDTO>> {
        return try {
            val response = apiService.getWeeklyTokens()
            if (response.success && response.data != null) {
                Result.success(response.data!!.tokens)
            } else {
                Result.failure(Exception(response.message))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
