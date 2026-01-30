package com.barath.gceshostel.data.repository

import com.barath.common.dto.ReviewRequest
import com.barath.common.dto.ReviewSummary
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.domain.repository.ReviewRepository
import javax.inject.Inject

class ReviewRepositoryImpl @Inject constructor(
    private val apiService: ApiService
) : ReviewRepository {

    override suspend fun submitReview(request: ReviewRequest): Result<String> {
        return try {
            val response = apiService.submitReview(request)
            if (response.success && response.data != null) {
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
            val response = apiService.getAnalytics()
            if (response.success && response.data != null) {
                Result.success(response.data!!)
            } else {
                Result.failure(Exception(response.message ?: "Failed to fetch analytics"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getTodayReviewStats(): Result<com.barath.common.dto.DailyReviewStats> {
        return try {
            val response = apiService.getTodayReviewStats()
             if (response.success && response.data != null) {
                Result.success(response.data!!)
            } else {
                Result.failure(Exception(response.message ?: "Failed to fetch today stats"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
