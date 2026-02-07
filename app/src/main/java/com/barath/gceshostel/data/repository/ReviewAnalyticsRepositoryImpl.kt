package com.barath.gceshostel.data.repository

import com.barath.common.dto.AdminAnalyticsDTO
import com.barath.common.dto.DateRangeRequest
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.domain.repository.ReviewAnalyticsRepository
import javax.inject.Inject

class ReviewAnalyticsRepositoryImpl @Inject constructor(
    private val apiService: ApiService
) : ReviewAnalyticsRepository {
    
    override suspend fun getAdminAnalytics(startDate: String, endDate: String): Result<AdminAnalyticsDTO> {
        return try {
            val response = apiService.getAdminAnalytics(
                DateRangeRequest(startDate = startDate, endDate = endDate)
            )
            
            if (response.success && response.data != null) {
                Result.success(response.data!!)
            } else {
                Result.failure(Exception(response.message ?: "Failed to fetch analytics"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
