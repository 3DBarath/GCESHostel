package com.barath.gceshostel.data.repository

import com.barath.common.dto.ReviewRequest
import com.barath.common.dto.ReviewSummary
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.domain.repository.ReviewRepository
import kotlinx.coroutines.flow.firstOrNull
import javax.inject.Inject

class ReviewRepositoryImpl @Inject constructor(
    private val apiService: ApiService,
    private val sessionManager: com.barath.gceshostel.data.local.SessionManager
) : ReviewRepository {

    // In-memory cache for frequently accessed but volatile data
    private var cachedTodayStats: com.barath.common.dto.DailyReviewStats? = null

    override suspend fun submitReview(request: ReviewRequest): Result<String> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.submitReview(request)
            if (response.success && response.data != null) {
                // Invalidate Cache on new review so stats update
                sessionManager.invalidateAnalytics()
                cachedTodayStats = null // Invalidate in-memory cache
                response.data!!
            } else {
                throw Exception(response.message ?: "Failed to submit review")
            }
        }
    }

    override suspend fun getReviewStats(date: String, mealTime: String): Result<ReviewSummary> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.getReviewStats(date, mealTime)
            if (response.success && response.data != null) {
                response.data!!
            } else {
                throw Exception(response.message ?: "Failed to fetch stats")
            }
        }
    }

    override suspend fun getAnalytics(): Result<List<com.barath.common.dto.FoodAnalyticsDTO>> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            // 1. Check Cache
            val cached = sessionManager.getAnalytics().firstOrNull()
            if (!cached.isNullOrEmpty()) {
                cached
            } else {
                val response = apiService.getAnalytics()
                if (response.success && response.data != null) {
                    sessionManager.saveAnalytics(response.data!!)
                    response.data!!
                } else {
                     if (!cached.isNullOrEmpty()) {
                        cached
                     } else {
                        throw Exception(response.message ?: "Failed to fetch analytics")
                     }
                }
            }
        }
    }

    override suspend fun getTodayReviewStats(): Result<com.barath.common.dto.DailyReviewStats> {
        if (cachedTodayStats != null) return Result.success(cachedTodayStats!!)
        
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.getTodayReviewStats()
            if (response.success && response.data != null) {
                cachedTodayStats = response.data
                response.data!!
            } else {
                throw Exception(response.message ?: "Failed to fetch today stats")
            }
        }
    }
}
