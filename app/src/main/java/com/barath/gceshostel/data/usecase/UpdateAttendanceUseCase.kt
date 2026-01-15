package com.barath.gceshostel.data.usecase

import com.barath.common.dto.AttendanceRequest
import com.barath.gceshostel.data.cloud.ApiService
import javax.inject.Inject

class UpdateAttendanceUseCase @Inject constructor(private val apiService: ApiService) {
    suspend operator fun invoke(id: String, isPresent: Boolean): String {
        if (id.isEmpty()) return "Invalid User"
        return try {
            apiService.update_attendance(AttendanceRequest(id = id, state = isPresent)).message

        } catch (e: Exception) {
            e.message.toString()
        }

    }
}