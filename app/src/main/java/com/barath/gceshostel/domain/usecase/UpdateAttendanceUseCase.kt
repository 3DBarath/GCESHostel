package com.barath.gceshostel.domain.usecase

import com.barath.common.dto.AttendanceRequest
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.data.local.SessionManager
import java.security.InvalidKeyException
import javax.inject.Inject

class UpdateAttendanceUseCase @Inject constructor(
    private val apiService: ApiService,
    private val sessionManager: SessionManager
) {
    suspend operator fun invoke(id: String, isPresent: Boolean): Result<String> {
        if (id.isEmpty()) return Result.failure(InvalidKeyException("Invalid User"))
        return try {
            val response = apiService.updateAttendance(AttendanceRequest(id = id, state = isPresent))
            if (response.success) {
                sessionManager.updateAttendance(isPresent = isPresent)
                Result.success(response.message)
            }else
            {
                Result.failure(Exception(response.message))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}