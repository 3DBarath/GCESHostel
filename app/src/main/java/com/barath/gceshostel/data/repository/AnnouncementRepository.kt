package com.barath.gceshostel.data.repository

import com.barath.common.dto.AnnouncementRequest
import com.barath.gceshostel.data.cloud.ApiService
import javax.inject.Inject

class AnnouncementRepository @Inject constructor(
    private val apiService: ApiService
) {
    suspend fun sendAnnouncement(request: AnnouncementRequest): Result<String> {
        return try {
            val response = apiService.createAnnouncement(request)
            if (response.success) {
                Result.success(response.message ?: "Success")
            } else {
                Result.failure(Exception(response.message ?: "Unknown Error"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchAnnouncements(): Result<List<com.barath.common.dto.AnnouncementResponse>> {
        return try {
            val response = apiService.getAnnouncements()
            if (response.success) {
                Result.success(response.data ?: emptyList())
            } else {
                Result.failure(Exception(response.message ?: "Unknown Error"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
