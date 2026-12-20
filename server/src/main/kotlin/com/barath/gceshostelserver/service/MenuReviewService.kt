package com.barath.gceshostelserver.service

import com.barath.common.dto.MealTime
import com.barath.common.dto.ReviewRequest
import com.barath.common.dto.ReviewSummary
import com.barath.common.exception.PermissionDeniedException
import com.barath.gceshostelserver.data.entity.MenuReviewEntity
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.repository.MenuReviewRepository
import org.springframework.transaction.annotation.Transactional
import org.springframework.stereotype.Service
import java.time.LocalDate

@Service
class MenuReviewService(
    private val repository: MenuReviewRepository,
    private val menuRepository: com.barath.gceshostelserver.repository.WeeklyMenuRepository,
    private val studentRepository: com.barath.gceshostelserver.repository.StudentRepository,
    private val dietPlanRepository: com.barath.gceshostelserver.repository.WeeklyDietPlanRepository,
    private val userRepository: com.barath.gceshostelserver.repository.UserRepository,
    private val awayService: com.barath.gceshostelserver.service.messreduction.MessReductionAwayService? = null
) {

    @Transactional
    fun submitReview(authenticatedUserId: String, request: ReviewRequest): String {
        val date = LocalDate.parse(request.reviewDate)
        val type = try {
            MealTime.valueOf(request.mealTime)
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid meal time")
        }

        val user = userRepository.findById(authenticatedUserId)
            .orElseThrow { IllegalArgumentException("User not found") }

        if (user is StudentEntity) {
            awayService?.requireNotLocked(authenticatedUserId, "Meal reviews")
            awayService?.requireNotAway(authenticatedUserId, date, "Meal reviews")
            // 1. Check Student Eligibility (Attendance/Presence)
            if (!user.attendance) {
                throw IllegalArgumentException("You are not registered for mess food.")
            }

            // 2. Check Diet Plan Opt-in (Default Weekly Plan)
            val dietPlan = dietPlanRepository.findById(authenticatedUserId).orElse(null)
            if (dietPlan == null) {
                throw IllegalArgumentException("Your meal plan is not set.")
            }

            val dayOfWeek = date.dayOfWeek
            val mealsForDay = when (dayOfWeek) {
                java.time.DayOfWeek.MONDAY -> dietPlan.mealPreferences.monday
                java.time.DayOfWeek.TUESDAY -> dietPlan.mealPreferences.tuesday
                java.time.DayOfWeek.WEDNESDAY -> dietPlan.mealPreferences.wednesday
                java.time.DayOfWeek.THURSDAY -> dietPlan.mealPreferences.thursday
                java.time.DayOfWeek.FRIDAY -> dietPlan.mealPreferences.friday
                java.time.DayOfWeek.SATURDAY -> dietPlan.mealPreferences.saturday
                java.time.DayOfWeek.SUNDAY -> dietPlan.mealPreferences.sunday
                else -> throw IllegalArgumentException("Invalid date")
            }

            val isOptedIn = when (type) {
                MealTime.BREAKFAST -> mealsForDay.breakfast
                MealTime.LUNCH -> mealsForDay.lunch
                MealTime.SNACKS -> true
                MealTime.DINNER -> mealsForDay.dinner
            }

            if (!isOptedIn) {
                throw IllegalArgumentException("You didn't opt for this ${type.name.lowercase()} in your plan.")
            }
        }

        if (repository.existsByStudentIdAndReviewDateAndMealTime(authenticatedUserId, date, type)) {

            throw IllegalArgumentException("You have already reviewed this meal.")
        }


        val now = java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Kolkata"))
        val today = now.toLocalDate()
        val currentTime = now.toLocalTime()


        if (date.isEqual(today)) {
            val allowedTime = when (type) {
                MealTime.BREAKFAST -> java.time.LocalTime.of(7, 30)
                MealTime.LUNCH -> java.time.LocalTime.of(12, 30)
                MealTime.SNACKS -> java.time.LocalTime.of(16, 30)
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
            studentId = authenticatedUserId,
            mealTime = type,
            reviewDate = date,
            rating = request.rating,
            comment = if (sanitizedComment.isNullOrBlank()) null else sanitizedComment
        )

        repository.save(entity)
        return "Review submitted successfully"
    }

    @Transactional
    fun deleteReview(userId: String, reviewId: Long) {
        val user = userRepository.findById(userId).orElse(null)
        if (user is StudentEntity) awayService?.requireNotLocked(userId, "Meal reviews")
        val role = user?.role ?: "NONE"
        val isAdmin = role == "DEV_ADMIN" || role == "STAFF_ADMIN" || role == "HEAD"
        if (!isAdmin) {
            val review = repository.findById(reviewId).orElse(null)
            if (review == null || review.studentId != userId) {
                throw PermissionDeniedException("You can only delete your own reviews")
            }
        } else if (!repository.existsById(reviewId)) {
            throw PermissionDeniedException("Review not found")
        }
        repository.deleteById(reviewId)
    }

    @Transactional(readOnly = true)
    fun getStats(date: LocalDate, mealTime: String): ReviewSummary {
        val type = try {
            MealTime.valueOf(mealTime)
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid meal time")
        }
        return repository.getStats(date, type)
    }

    @Transactional(readOnly = true)
    fun getAnalytics(): List<com.barath.common.dto.FoodAnalyticsDTO> {
        val rawStats = repository.getAggregatedStats()


        val menus = menuRepository.findAll()

        val menuMap = menus.associateBy { it.mealTime }

        return rawStats.map { row ->
            val mealTime = row[0] as? MealTime ?: throw IllegalArgumentException("Invalid meal time in analytics data")
            val dayName = (row[1] as? String ?: "").trim().uppercase()
            val avgRating = (row[2] as? Number ?: 0.0).toDouble()
            val count = (row[3] as? Number ?: 0L).toLong()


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
