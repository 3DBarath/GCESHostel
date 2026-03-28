package com.barath.common.dto

import kotlinx.serialization.Serializable

@Serializable
data class ReviewRequest(
    val studentId: String,
    val mealTime: String,
    val reviewDate: String,
    val rating: Int,
    val comment: String? = null
)

@Serializable
data class ReviewSummary(
    val averageRating: Double,
    val totalReviews: Long
)

@Serializable
data class FoodAnalyticsDTO(
    val day: String,
    val mealType: String,
    val foodName: String,
    val averageRating: Double,
    val totalReviews: Long,
    val verdict: String
)

@Serializable
data class DailyReviewStats(
    val overallAverage: Double,
    val totalReviews: Long,
    val breakfastStats: ReviewSummary,
    val lunchStats: ReviewSummary,
    val dinnerStats: ReviewSummary
)


@Serializable
data class DateRangeRequest(
    val startDate: String,
    val endDate: String
)

@Serializable
enum class TrendDirection {
    UP, DOWN, STABLE
}

@Serializable
data class RangeSummaryDTO(
    val avgRating: Double,
    val totalVotes: Long,
    val weightedScore: Double,
    val trend: TrendDirection,
    val verdict: String,
    val participationRate: Double
)

@Serializable
data class DailyRating(
    val date: String,
    val avgRating: Double,
    val voteCount: Long
)

@Serializable
data class ItemPerformanceDTO(
    val itemName: String,
    val mealType: String,
    val avgRating: Double,
    val totalVotes: Long,
    val weightedScore: Double,
    val verdict: String,
    val trend: TrendDirection,
    val dailyBreakdown: List<DailyRating>
)

@Serializable
data class MealPerformanceDTO(
    val mealType: String,
    val avgRating: Double,
    val totalVotes: Long,
    val weightedScore: Double,
    val verdict: String,
    val trend: TrendDirection,
    val topItems: List<String>,
    val worstItems: List<String>
)

@Serializable
data class ParticipationPoint(
    val date: String,
    val reviewCount: Long,
    val eligibleStudents: Long,
    val rate: Double
)

@Serializable
data class AdminAnalyticsDTO(
    val dateRange: String,
    val overallStats: RangeSummaryDTO,
    val bestItems: List<ItemPerformanceDTO>,
    val worstItems: List<ItemPerformanceDTO>,
    val mealBreakdown: List<MealPerformanceDTO>,
    val participationTrend: List<ParticipationPoint>,
    val dailyTrend: List<DailyRating> = emptyList(),
    val confidenceScore: Double
)


