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

// ===== NEW: Range-Based Analytics DTOs =====

@Serializable
data class DateRangeRequest(
    val startDate: String, // YYYY-MM-DD
    val endDate: String     // YYYY-MM-DD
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
    val participationRate: Double // percentage of eligible students who reviewed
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
    val dailyTrend: List<DailyRating> = emptyList(), // Added daily trend for graph
    val confidenceScore: Double // 0-100 based on vote counts
)


