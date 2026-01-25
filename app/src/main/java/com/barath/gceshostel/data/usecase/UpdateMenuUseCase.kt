package com.barath.gceshostel.data.usecase

import com.barath.common.data.Menu
import com.barath.common.dto.MessageResponse
import com.barath.gceshostel.data.cloud.ApiService
import javax.inject.Inject

class UpdateMenuUseCase @Inject constructor(private val apiService: ApiService) {
    suspend operator fun invoke(menu: Menu): Result<MessageResponse> {
        try {
            val response = apiService.update_menu(menu = menu)
            if (response.success) {
                return Result.success(response)
            }
            return Result.failure(Exception(response.message))
        } catch (e: Exception) {
            return Result.failure(Exception(""))
        }
    }
}