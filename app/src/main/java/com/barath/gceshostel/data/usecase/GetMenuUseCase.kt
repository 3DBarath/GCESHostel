package com.barath.gceshostel.data.usecase

import com.barath.common.dto.MenuResponse
import com.barath.gceshostel.data.cloud.ApiService
import javax.inject.Inject

class GetMenuUseCase @Inject constructor(private val apiService: ApiService) {
    suspend operator fun invoke(): Result<MenuResponse> {
        try {
            val response = apiService.get_menu()
            if (response.success) {
                return Result.success(response)
            }
            return Result.failure(Exception(response.message))
        } catch (e: Exception) {
            return Result.failure(Exception(""))
        }
    }
}