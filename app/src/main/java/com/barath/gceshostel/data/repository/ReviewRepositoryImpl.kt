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
        return try {
            val response = apiService.submitReview(request)
            if (response.success && response.data != null) {
                // Invalidate Cache on new review so stats update
                sessionManager.invalidateAnalytics()
                cachedTodayStats = null // Invalidate in-memory cache
                Result.success(response.data!!)
            } else {
                Result.failure(Exception(response.message ?: "Failed to submit review"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getReviewStats(date: String, mealTime: String): Result<ReviewSummary> {
        return try {
            val response = apiService.getReviewStats(date, mealTime)
            if (response.success && response.data != null) {
                Result.success(response.data!!)
            } else {
                Result.failure(Exception(response.message ?: "Failed to fetch stats"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getAnalytics(): Result<List<com.barath.common.dto.FoodAnalyticsDTO>> {
        return try {
            // 1. Check Cache
            val cached = sessionManager.getAnalytics().firstOrNull()
            if (!cached.isNullOrEmpty()) {
                return Result.success(cached)
            }

            val response = apiService.getAnalytics()
            if (response.success && response.data != null) {
                sessionManager.saveAnalytics(response.data!!)
                Result.success(response.data!!)
            } else {
                if (!cached.isNullOrEmpty()) {
                    Result.success(cached)
                } else {
                    Result.failure(Exception(response.message ?: "Failed to fetch analytics"))
                }
            }
        } catch (e: Exception) {
            val cached = sessionManager.getAnalytics().firstOrNull()
            if (!cached.isNullOrEmpty()) {
                Result.success(cached)
            } else {
                Result.failure(e)
            }
        }
    }

    override suspend fun getTodayReviewStats(): Result<com.barath.common.dto.DailyReviewStats> {
        if (cachedTodayStats != null) return Result.success(cachedTodayStats!!)

        return try {
            val response = apiService.getTodayReviewStats()
            if (response.success && response.data != null) {
                cachedTodayStats = response.data
                Result.success(response.data!!)
            } else {
                Result.failure(Exception(response.message ?: "Failed to fetch today stats"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
