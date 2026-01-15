package com.barath.gceshostel.data.usecase

import com.barath.common.dto.AttendanceRequest
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.data.local.SessionManager
import javax.inject.Inject

class UpdateAttendanceUseCase @Inject constructor(
    private val apiService: ApiService,
    private val sessionManager: SessionManager
) {
    suspend operator fun invoke(id: String, isPresent: Boolean): String {
        if (id.isEmpty()) return "Invalid User"
        return try {
            val response = apiService.update_attendance(AttendanceRequest(id = id, state = isPresent))
            if (response.success) sessionManager.updateAttendance(isPresent = isPresent)
            response.message
        } catch (e: Exception) {
            e.message.toString()
        }

    }
}