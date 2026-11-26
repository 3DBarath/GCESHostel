package com.barath.gceshostel.data.repository

import com.barath.common.dto.AnnouncementPagedResponse
import com.barath.common.dto.AnnouncementRequest
import com.barath.common.dto.AnnouncementResponse
import com.barath.gceshostel.data.cloud.ApiService
import com.google.firebase.crashlytics.FirebaseCrashlytics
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
            runCatching { FirebaseCrashlytics.getInstance().recordException(e) }
            Result.failure(e)
        }
    }

    suspend fun fetchAnnouncements(): Result<List<AnnouncementResponse>> {
        return try {
            val response = apiService.getAnnouncements()
            if (response.success) {
                Result.success(response.data?.announcements ?: emptyList())
            } else {
                Result.failure(Exception(response.message ?: "Unknown Error"))
            }
        } catch (e: Exception) {
            runCatching { FirebaseCrashlytics.getInstance().recordException(e) }
            Result.failure(e)
        }
    }

    suspend fun fetchAnnouncementsPaged(page: Int, size: Int = 20): Result<AnnouncementPagedResponse> {
        return try {
            val response = apiService.getAnnouncementsPaged(page, size)
            if (response.success && response.data != null) {
                Result.success(response.data!!)
            } else {
                Result.failure(Exception(response.message ?: "Unknown Error"))
            }
        } catch (e: Exception) {
            runCatching { FirebaseCrashlytics.getInstance().recordException(e) }
            Result.failure(e)
        }
    }
}
