package com.barath.gceshostelserver.service

import com.barath.common.dto.ReviewRequest
import com.barath.common.dto.ReviewSummary
import com.barath.gceshostelserver.data.entity.MealTime
import com.barath.gceshostelserver.data.entity.MenuReviewEntity
import com.barath.gceshostelserver.repository.MenuReviewRepository
import jakarta.transaction.Transactional
import org.springframework.stereotype.Service
import java.time.LocalDate

@Service
class MenuReviewService(
    private val repository: MenuReviewRepository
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
            // Option: Update existing? Or throw. For now, strict policy: One vote per meal.
            throw IllegalArgumentException("You have already reviewed this meal.")
        }

        val entity = MenuReviewEntity(
            studentId = request.studentId,
            mealTime = type,
            reviewDate = date,
            rating = request.rating,
            comment = request.comment
        )

        repository.save(entity)
        return "Review submitted successfully"
    }

    fun getStats(date: LocalDate, mealTime: String): ReviewSummary {
         val type = try {
            MealTime.valueOf(mealTime)
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid meal time")
        }
        return repository.getStats(date, type)
    }
}
