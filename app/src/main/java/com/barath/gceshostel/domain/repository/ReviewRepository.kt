package com.barath.gceshostel.domain.repository

import com.barath.common.dto.FoodAnalyticsDTO
import com.barath.common.dto.ReviewRequest
import com.barath.common.dto.ReviewSummary

interface ReviewRepository {
    suspend fun submitReview(request: ReviewRequest): Result<String>
    suspend fun getReviewStats(date: String, mealTime: String): Result<ReviewSummary>
    suspend fun getAnalytics(): Result<List<FoodAnalyticsDTO>>
    suspend fun getTodayReviewStats(): Result<com.barath.common.dto.DailyReviewStats>
}
