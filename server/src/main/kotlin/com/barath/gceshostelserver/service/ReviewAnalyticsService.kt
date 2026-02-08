package com.barath.gceshostelserver.service

import com.barath.common.dto.*
import com.barath.gceshostelserver.repository.MenuReviewRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.WeeklyMenuRepository
import org.springframework.stereotype.Service
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.log10

@Service
class ReviewAnalyticsService(
    private val reviewRepository: MenuReviewRepository,
    private val menuRepository: WeeklyMenuRepository,
    private val userRepository: UserRepository
) {

    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    /**
     * Get comprehensive summary for a date range
     */
    fun getRangeSummary(startDate: LocalDate, endDate: LocalDate): RangeSummaryDTO {
        val reviews = reviewRepository.findByDateRange(startDate, endDate)
        
        if (reviews.isEmpty()) {
            return RangeSummaryDTO(
                avgRating = 0.0,
                totalVotes = 0,
                weightedScore = 0.0,
                trend = TrendDirection.STABLE,
                verdict = "No Data",
                participationRate = 0.0
            )
        }

        val avgRating = reviews.map { it.rating }.average()
        val totalVotes = reviews.size.toLong()
        val weightedScore = calculateWeightedScore(avgRating, totalVotes)
        val verdict = getVerdict(avgRating)
        
        // Calculate trend
        val dailyTrend = reviewRepository.getDailyTrend(startDate, endDate)
        val trend = detectTrend(dailyTrend.map { row ->
            DailyRating(
                date = (row[0] as LocalDate).format(dateFormatter),
                avgRating = (row[1] as Number).toDouble(),
                voteCount = (row[2] as Number).toLong()
            )
        })

        // Calculate participation rate
        val totalEligibleStudents = userRepository.count() // All students
        val uniqueParticipants = reviews.map { it.studentId }.distinct().size
        val participationRate = if (totalEligibleStudents > 0) {
            (uniqueParticipants.toDouble() / totalEligibleStudents.toDouble()) * 100
        } else 0.0

        return RangeSummaryDTO(
            avgRating = avgRating,
            totalVotes = totalVotes,
            weightedScore = weightedScore,
            trend = trend,
            verdict = verdict,
            participationRate = participationRate
        )
    }

    /**
     * Get performance metrics for a specific food item
     */
    fun getItemPerformance(itemName: String, startDate: LocalDate, endDate: LocalDate): ItemPerformanceDTO? {
        val reviews = reviewRepository.findByDateRange(startDate, endDate)
        val menus = menuRepository.findAll()
        
        // Find reviews for this specific item by matching menu
        val itemReviews = reviews.filter { review ->
            val menu = menus.find { it.mealTime == review.mealTime }
            menu?.let { 
                val dayFood = getDayFood(menu, review.reviewDate)
                dayFood == itemName
            } ?: false
        }

        if (itemReviews.isEmpty()) return null

        val avgRating = itemReviews.map { it.rating }.average()
        val totalVotes = itemReviews.size.toLong()
        val weightedScore = calculateWeightedScore(avgRating, totalVotes)
        val verdict = getVerdict(avgRating)
        val mealType = itemReviews.firstOrNull()?.mealTime?.name ?: "UNKNOWN"

        // Daily breakdown
        val dailyBreakdown = itemReviews.groupBy { it.reviewDate }
            .map { (date, reviews) ->
                DailyRating(
                    date = date.format(dateFormatter),
                    avgRating = reviews.map { it.rating }.average(),
                    voteCount = reviews.size.toLong()
                )
            }.sortedBy { it.date }

        val trend = detectTrend(dailyBreakdown)

        return ItemPerformanceDTO(
            itemName = itemName,
            mealType = mealType,
            avgRating = avgRating,
            totalVotes = totalVotes,
            weightedScore = weightedScore,
            verdict = verdict,
            trend = trend,
            dailyBreakdown = dailyBreakdown
        )
    }

    /**
     * Get performance metrics for a specific meal type (BREAKFAST, LUNCH, DINNER)
     */
    fun getMealPerformance(mealType: MealTime, startDate: LocalDate, endDate: LocalDate): MealPerformanceDTO {
        val reviews = reviewRepository.findByDateRange(startDate, endDate)
            .filter { it.mealTime == mealType }

        if (reviews.isEmpty()) {
            return MealPerformanceDTO(
                mealType = mealType.name,
                avgRating = 0.0,
                totalVotes = 0,
                weightedScore = 0.0,
                verdict = "No Data",
                trend = TrendDirection.STABLE,
                topItems = emptyList(),
                worstItems = emptyList()
            )
        }

        val avgRating = reviews.map { it.rating }.average()
        val totalVotes = reviews.size.toLong()
        val weightedScore = calculateWeightedScore(avgRating, totalVotes)
        val verdict = getVerdict(avgRating)

        // Calculate trend
        val dailyTrend = reviews.groupBy { it.reviewDate }
            .map { (date, dayReviews) ->
                DailyRating(
                    date = date.format(dateFormatter),
                    avgRating = dayReviews.map { it.rating }.average(),
                    voteCount = dayReviews.size.toLong()
                )
            }.sortedBy { it.date }

        val trend = detectTrend(dailyTrend)

        // Find top and worst items
        val menus = menuRepository.findAll()
        val itemRatings = reviews.groupBy { review ->
            val menu = menus.find { it.mealTime == review.mealTime }
            menu?.let { getDayFood(menu, review.reviewDate) } ?: "Unknown"
        }.mapValues { (_, reviews) -> reviews.map { it.rating }.average() }

        val sortedItems = itemRatings.entries.sortedByDescending { it.value }
        val topItems = sortedItems.take(3).map { it.key }
        val worstItems = sortedItems.takeLast(3).reversed().map { it.key }

        return MealPerformanceDTO(
            mealType = mealType.name,
            avgRating = avgRating,
            totalVotes = totalVotes,
            weightedScore = weightedScore,
            verdict = verdict,
            trend = trend,
            topItems = topItems,
            worstItems = worstItems
        )
    }

    /**
     * Get comprehensive admin analytics for dashboard
     */
    fun getAdminAnalytics(startDate: LocalDate, endDate: LocalDate): AdminAnalyticsDTO {
        val overallStats = getRangeSummary(startDate, endDate)
        val reviews = reviewRepository.findByDateRange(startDate, endDate)
        val menus = menuRepository.findAll()

        // Get all unique food items with their performance
        val itemPerformances = getAllItemPerformances(reviews, menus, startDate, endDate)

        val bestItems = itemPerformances
            .sortedByDescending { it.weightedScore }
            .take(50)

        val worstItems = itemPerformances
            .filter { it.totalVotes > 0 }
            .sortedBy { it.avgRating }
            .take(50)

        // Meal breakdown
        val mealBreakdown = MealTime.entries.map { mealType ->
            getMealPerformance(mealType, startDate, endDate)
        }

        // Participation trend
        val participationTrend = getParticipationTrend(startDate, endDate)

        // Confidence score (0-100) based on total votes and consistency
        val confidenceScore = calculateConfidenceScore(reviews, startDate, endDate)

        // Trend graph data
        val dailyTrendRaw = reviewRepository.getDailyTrend(startDate, endDate)
        val dailyTrend = dailyTrendRaw.map { row ->
            DailyRating(
                date = (row[0] as LocalDate).format(dateFormatter),
                avgRating = (row[1] as Number).toDouble(),
                voteCount = (row[2] as Number).toLong()
            )
        }

        return AdminAnalyticsDTO(
            dateRange = "${startDate.format(dateFormatter)} to ${endDate.format(dateFormatter)}",
            overallStats = overallStats,
            bestItems = bestItems,
            worstItems = worstItems,
            mealBreakdown = mealBreakdown,
            participationTrend = participationTrend,
            dailyTrend = dailyTrend,
            confidenceScore = confidenceScore
        )

    }

    // ===== HELPER METHODS =====

    private fun calculateWeightedScore(avgRating: Double, totalVotes: Long): Double {
        if (totalVotes == 0L) return 0.0
        return avgRating * log10((totalVotes + 1).toDouble())
    }

    private fun getVerdict(avgRating: Double): String {
        return when {
            avgRating >= 4.5 -> "Student Favorite"
            avgRating >= 3.5 -> "Good Choice"
            avgRating >= 2.5 -> "Average"
            else -> "Needs Improvement"
        }
    }

    private fun detectTrend(dailyRatings: List<DailyRating>): TrendDirection {
        if (dailyRatings.size < 3) return TrendDirection.STABLE

        val firstHalf = dailyRatings.take(dailyRatings.size / 2)
        val secondHalf = dailyRatings.drop(dailyRatings.size / 2)

        if (firstHalf.isEmpty() || secondHalf.isEmpty()) return TrendDirection.STABLE

        val firstAvg = firstHalf.map { it.avgRating }.average()
        val secondAvg = secondHalf.map { it.avgRating }.average()

        val diff = secondAvg - firstAvg

        return when {
            diff > 0.3 -> TrendDirection.UP
            diff < -0.3 -> TrendDirection.DOWN
            else -> TrendDirection.STABLE
        }
    }

    private fun getDayFood(menu: com.barath.gceshostelserver.data.entity.WeeklyMenuEntity, date: LocalDate): String {
        return when (date.dayOfWeek.name) {
            "MONDAY" -> menu.monday
            "TUESDAY" -> menu.tuesday
            "WEDNESDAY" -> menu.wednesday
            "THURSDAY" -> menu.thursday
            "FRIDAY" -> menu.friday
            "SATURDAY" -> menu.saturday
            "SUNDAY" -> menu.sunday
            else -> "Unknown"
        } ?: "Not Set"
    }

    private fun getAllItemPerformances(
        reviews: List<com.barath.gceshostelserver.data.entity.MenuReviewEntity>,
        menus: List<com.barath.gceshostelserver.data.entity.WeeklyMenuEntity>,
        startDate: LocalDate,
        endDate: LocalDate
    ): List<ItemPerformanceDTO> {
        // Group reviews by item
        val itemReviewsMap = reviews.groupBy { review ->
            val menu = menus.find { it.mealTime == review.mealTime }
            val itemName = menu?.let { getDayFood(menu, review.reviewDate) } ?: "Unknown"
            Pair(itemName, review.mealTime.name)
        }

        return itemReviewsMap.map { (key, itemReviews) ->
            val (itemName, mealType) = key
            val avgRating = itemReviews.map { it.rating }.average()
            val totalVotes = itemReviews.size.toLong()
            val weightedScore = calculateWeightedScore(avgRating, totalVotes)
            val verdict = getVerdict(avgRating)

            val dailyBreakdown = itemReviews.groupBy { it.reviewDate }
                .map { (date, reviews) ->
                    DailyRating(
                        date = date.format(dateFormatter),
                        avgRating = reviews.map { it.rating }.average(),
                        voteCount = reviews.size.toLong()
                    )
                }.sortedBy { it.date }

            val trend = detectTrend(dailyBreakdown)

            ItemPerformanceDTO(
                itemName = itemName,
                mealType = mealType,
                avgRating = avgRating,
                totalVotes = totalVotes,
                weightedScore = weightedScore,
                verdict = verdict,
                trend = trend,
                dailyBreakdown = dailyBreakdown
            )
        }
    }

    private fun getParticipationTrend(startDate: LocalDate, endDate: LocalDate): List<ParticipationPoint> {
        val eligibleStudents = userRepository.count()
        val rangeStats = reviewRepository.getParticipantCountByRange(startDate, endDate)
        
        // Convert DB result to map for easy lookup
        val statsMap = rangeStats.associate { row ->
            (row[0] as LocalDate) to (row[1] as Number).toLong()
        }

        val points = mutableListOf<ParticipationPoint>()
        var currentDate = startDate

        // Fill in all dates in range, using 0 for missing data
        while (!currentDate.isAfter(endDate)) {
            val participantCount = statsMap[currentDate] ?: 0L
            val rate = if (eligibleStudents > 0) {
                (participantCount.toDouble() / eligibleStudents.toDouble()) * 100
            } else 0.0

            points.add(
                ParticipationPoint(
                    date = currentDate.format(dateFormatter),
                    reviewCount = participantCount,
                    eligibleStudents = eligibleStudents,
                    rate = rate
                )
            )
            currentDate = currentDate.plusDays(1)
        }

        return points
    }

    private fun calculateConfidenceScore(
        reviews: List<com.barath.gceshostelserver.data.entity.MenuReviewEntity>,
        startDate: LocalDate,
        endDate: LocalDate
    ): Double {
        if (reviews.isEmpty()) return 0.0

        val dayCount = java.time.temporal.ChronoUnit.DAYS.between(startDate, endDate) + 1
        val avgReviewsPerDay = reviews.size.toDouble() / dayCount.toDouble()
        val eligibleStudents = userRepository.count()

        // Confidence based on:
        // 1. Average reviews per day (max 50 points)
        // 2. Participation rate (max 50 points)
        val reviewScore = minOf(50.0, (avgReviewsPerDay / 10.0) * 50.0)
        val participationScore = if (eligibleStudents > 0) {
            minOf(50.0, (reviews.map { it.studentId }.distinct().size.toDouble() / eligibleStudents.toDouble()) * 50.0)
        } else 0.0

        return reviewScore + participationScore
    }
}
