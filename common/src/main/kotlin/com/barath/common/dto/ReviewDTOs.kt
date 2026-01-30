package com.barath.common.dto

import kotlinx.serialization.Serializable

@Serializable
data class ReviewRequest(
    val studentId: String,
    val mealTime: String, // BREAKFAST, LUNCH, DINNER
    val reviewDate: String, // YYYY-MM-DD
    val rating: Int, // 1-5
    val comment: String? = null
)

@Serializable
data class ReviewSummary(
    val averageRating: Double,
    val totalReviews: Long
)

@Serializable
data class FoodAnalyticsDTO(
    val day: String,       // "MONDAY"
    val mealType: String,  // "LUNCH"
    val foodName: String,  // "Veg Biryani"
    val averageRating: Double,
    val totalReviews: Long,
    val verdict: String    // "Student Favorite" vs "Needs Improvement"
)
@Serializable
data class DailyReviewStats(
    val overallAverage: Double,
    val totalReviews: Long,
    val breakfastStats: ReviewSummary,
    val lunchStats: ReviewSummary,
    val dinnerStats: ReviewSummary
)
