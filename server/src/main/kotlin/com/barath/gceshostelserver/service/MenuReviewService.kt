package com.barath.gceshostelserver.service

import com.barath.common.dto.MealTime
import com.barath.common.dto.ReviewRequest
import com.barath.common.dto.ReviewSummary
import com.barath.gceshostelserver.data.entity.MenuReviewEntity
import com.barath.gceshostelserver.repository.MenuReviewRepository
import jakarta.transaction.Transactional
import org.springframework.stereotype.Service
import java.time.LocalDate

@Service
class MenuReviewService(
    private val repository: MenuReviewRepository,
    private val menuRepository: com.barath.gceshostelserver.repository.WeeklyMenuRepository
) {

    @Transactional
    fun submitReview(request: ReviewRequest): String {
        val date = LocalDate.parse(request.reviewDate)
        val type = try {
            MealTime.valueOf(request.mealTime)
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid meal time")
        }

        if (repository.existsByStudentIdAndReviewDateAndMealTime(request.studentId, date, type)) {

            throw IllegalArgumentException("You have already reviewed this meal.")
        }


        val now = java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Kolkata"))
        val today = now.toLocalDate()
        val currentTime = now.toLocalTime()


        if (date == today) {
            val allowedTime = when (type) {
                MealTime.BREAKFAST -> java.time.LocalTime.of(7, 30)
                MealTime.LUNCH -> java.time.LocalTime.of(12, 30)
                MealTime.DINNER -> java.time.LocalTime.of(19, 30)
            }
            if (currentTime.isBefore(allowedTime)) {
                throw IllegalArgumentException("${type.name} review opens at ${allowedTime}")
            }
        }

        if (date.isAfter(today)) {
            throw IllegalArgumentException("Cannot review future meals.")
        }


        val sanitizedComment = request.comment?.replace(Regex("<[^>]*>"), "")?.trim()

        val entity = MenuReviewEntity(
            studentId = request.studentId,
            mealTime = type,
            reviewDate = date,
            rating = request.rating,
            comment = if (sanitizedComment.isNullOrBlank()) null else sanitizedComment
        )

        repository.save(entity)
        return "Review submitted successfully"
    }

    @Transactional
    fun deleteReview(reviewId: Long) {
        if (!repository.existsById(reviewId)) {
            throw IllegalArgumentException("Review not found")
        }
        repository.deleteById(reviewId)
    }

    fun getStats(date: LocalDate, mealTime: String): ReviewSummary {
        val type = try {
            MealTime.valueOf(mealTime)
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid meal time")
        }
        return repository.getStats(date, type)
    }

    fun getAnalytics(): List<com.barath.common.dto.FoodAnalyticsDTO> {
        val rawStats = repository.getAggregatedStats()


        val menus = menuRepository.findAll()

        val menuMap = menus.associateBy { it.mealTime }

        return rawStats.map { row ->
            val mealTime = row[0] as MealTime
            val dayName = (row[1] as String).trim().uppercase()
            val avgRating = (row[2] as Number).toDouble()
            val count = (row[3] as Number).toLong()


            val menuEntity = menuMap[mealTime]
            val foodName = when (dayName) {
                "MONDAY" -> menuEntity?.monday
                "TUESDAY" -> menuEntity?.tuesday
                "WEDNESDAY" -> menuEntity?.wednesday
                "THURSDAY" -> menuEntity?.thursday
                "FRIDAY" -> menuEntity?.friday
                "SATURDAY" -> menuEntity?.saturday
                "SUNDAY" -> menuEntity?.sunday
                else -> "Unknown"
            } ?: "Not Set"

            val verdict = when {
                avgRating >= 4.5 -> "Student Favorite"
                avgRating >= 3.5 -> "Good Choice"
                avgRating >= 2.5 -> "Average"
                else -> "Needs Improvement"
            }

            com.barath.common.dto.FoodAnalyticsDTO(
                day = dayName,
                mealType = mealTime.name,
                foodName = foodName,
                averageRating = avgRating,
                totalReviews = count,
                verdict = verdict
            )
        }.sortedByDescending { it.averageRating }
    }

    fun getDailyStats(date: LocalDate): com.barath.common.dto.DailyReviewStats {
        val reviews = repository.findByReviewDate(date)

        val overallAvg = if (reviews.isEmpty()) 0.0 else reviews.map { it.rating }.average()
        val total = reviews.size.toLong()

        fun getSummary(type: MealTime): ReviewSummary {
            val typeReviews = reviews.filter { it.mealTime == type }
            return ReviewSummary(
                averageRating = if (typeReviews.isEmpty()) 0.0 else typeReviews.map { it.rating }.average(),
                totalReviews = typeReviews.size.toLong()
            )
        }

        return com.barath.common.dto.DailyReviewStats(
            overallAverage = overallAvg,
            totalReviews = total,
            breakfastStats = getSummary(MealTime.BREAKFAST),
            lunchStats = getSummary(MealTime.LUNCH),
            dinnerStats = getSummary(MealTime.DINNER)
        )
    }
}
