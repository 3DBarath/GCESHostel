package com.barath.gceshostel.domain.usecase

import com.barath.common.dto.ViewAttendanceResponse
import com.barath.gceshostel.data.cloud.ApiService
import javax.inject.Inject

class GetAttendanceUseCase @Inject constructor(private val apiService: ApiService) {
    suspend operator fun invoke(): Result<ViewAttendanceResponse> {
        try {
            val response = apiService.getAttendance()
            if (response.success) {
                return Result.success(response)
            }
            return Result.failure(Exception(response.message))
        } catch (e: Exception) {
            return Result.failure(Exception(""))
        }
    }
}