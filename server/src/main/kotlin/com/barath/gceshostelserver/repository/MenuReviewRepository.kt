package com.barath.gceshostelserver.repository

import com.barath.common.dto.ReviewSummary
import com.barath.gceshostelserver.data.entity.MealTime
import com.barath.gceshostelserver.data.entity.MenuReviewEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository
import java.time.LocalDate

@Repository
interface MenuReviewRepository : JpaRepository<MenuReviewEntity, Long> {

    @Query("SELECT new com.barath.common.dto.ReviewSummary(COALESCE(AVG(r.rating), 0.0), COUNT(r.id)) " +
           "FROM MenuReviewEntity r WHERE r.reviewDate = :date AND r.mealTime = :type")
    fun getStats(date: LocalDate, type: MealTime): ReviewSummary
    
    // Check if user already reviewed
    fun existsByStudentIdAndReviewDateAndMealTime(studentId: String, reviewDate: LocalDate, mealTime: MealTime): Boolean
}
