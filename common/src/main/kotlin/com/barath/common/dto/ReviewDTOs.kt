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
