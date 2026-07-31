package com.barath.gceshostel.domain.usecase

import com.barath.common.dto.ViewTokenRequest
import com.barath.common.dto.ViewTokenResponse
import com.barath.gceshostel.data.cloud.ApiService
import jakarta.inject.Inject

class GetTokenUseCase @Inject constructor(private val apiService: ApiService) {
    suspend operator fun invoke(
        year: Int,
        dept: String,
        gender: String = "",
        tokenName: String,
        date: String? = null
    ): Result<ViewTokenResponse> {
        try {
            val response = apiService.getTokenByYearDept(
                viewTokenRequest = ViewTokenRequest(
                    year = year,
                    dept = dept,
                    gender = gender,
                    tokenName = tokenName,
                    date = date
                )
            )
            if (response.success) {
                return Result.success(response)
            }
            return Result.failure(Exception(response.message))
        } catch (e: Exception) {
            return Result.failure(Exception(e.message ?: "Failed to fetch token subscribers"))
        }
    }
}