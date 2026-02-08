package com.barath.gceshostelserver.repository

import com.barath.common.dto.MealTime
import com.barath.common.dto.ReviewSummary
import com.barath.gceshostelserver.data.entity.MenuReviewEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository
import java.time.LocalDate

@Repository
interface MenuReviewRepository : JpaRepository<MenuReviewEntity, Long> {

    @Query(
        "SELECT new com.barath.common.dto.ReviewSummary(COALESCE(AVG(r.rating), 0.0), COUNT(r.id)) " +
                "FROM MenuReviewEntity r WHERE r.reviewDate = :date AND r.mealTime = :type"
    )
    fun getStats(date: LocalDate, type: MealTime): ReviewSummary

    // Check if user already reviewed
    fun existsByStudentIdAndReviewDateAndMealTime(studentId: String, reviewDate: LocalDate, mealTime: MealTime): Boolean

    // Aggregate Analytics for the last N days (or all time / specific date range)
    // Here we want "Weekly" stats, but mapped to Day of Week.
    // For simplicity, we aggregate ALL Time for now, because we want to know if "Monday Lunch" is good generally.
    @Query(
        "SELECT r.mealTime, FUNCTION('to_char', r.reviewDate, 'FMDay'), AVG(r.rating), COUNT(r.id) " +
                "FROM MenuReviewEntity r " +
                "GROUP BY r.mealTime, FUNCTION('to_char', r.reviewDate, 'FMDay')"
    )
    fun getAggregatedStats(): List<Array<Any>>

    fun findByReviewDate(reviewDate: LocalDate): List<MenuReviewEntity>

    // ===== NEW: Range-Based Analytics Queries =====

    @Query(
        """
        SELECT r FROM MenuReviewEntity r 
        WHERE r.reviewDate BETWEEN :startDate AND :endDate
    """
    )
    fun findByDateRange(startDate: LocalDate, endDate: LocalDate): List<MenuReviewEntity>

    @Query(
        """
        SELECT AVG(r.rating), COUNT(r.id)
        FROM MenuReviewEntity r 
        WHERE r.reviewDate BETWEEN :startDate AND :endDate
    """
    )
    fun getRangeStats(startDate: LocalDate, endDate: LocalDate): Array<Any>

    @Query(
        """
        SELECT r.mealTime, AVG(r.rating), COUNT(r.id)
        FROM MenuReviewEntity r 
        WHERE r.reviewDate BETWEEN :startDate AND :endDate
        GROUP BY r.mealTime
    """
    )
    fun getMealStatsInRange(startDate: LocalDate, endDate: LocalDate): List<Array<Any>>

    @Query(
        """
        SELECT r.reviewDate, AVG(r.rating), COUNT(r.id)
        FROM MenuReviewEntity r
        WHERE r.reviewDate BETWEEN :startDate AND :endDate
        GROUP BY r.reviewDate
        ORDER BY r.reviewDate
    """
    )
    fun getDailyTrend(startDate: LocalDate, endDate: LocalDate): List<Array<Any>>

    @Query(
        """
        SELECT COUNT(DISTINCT r.studentId)
        FROM MenuReviewEntity r
        WHERE r.reviewDate = :date
    """
    )
    fun getParticipantCount(date: LocalDate): Long

    @Query(
        """
        SELECT r.reviewDate, COUNT(DISTINCT r.studentId)
        FROM MenuReviewEntity r
        WHERE r.reviewDate BETWEEN :startDate AND :endDate
        GROUP BY r.reviewDate
        ORDER BY r.reviewDate ASC
    """
    )
    fun getParticipantCountByRange(startDate: LocalDate, endDate: LocalDate): List<Array<Any>>
}

