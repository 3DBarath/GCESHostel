package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.StudentDailyStatusEntity
import com.barath.gceshostelserver.data.entity.StudentEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.util.*

@Repository
interface StudentDailyStatusRepository : JpaRepository<StudentDailyStatusEntity, String> {
    fun findByStudent(student: StudentEntity): Optional<StudentDailyStatusEntity>

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM StudentDailyStatusEntity s WHERE s.student.id = :studentId")
    fun findByStudentIdForUpdate(@org.springframework.data.repository.query.Param("studentId") studentId: String): Optional<StudentDailyStatusEntity>

    @Query("SELECT COUNT(s) FROM StudentDailyStatusEntity s WHERE s.next_day_bf = true")
    fun countNextDayBreakfast(): Int

    @Query("SELECT COUNT(s) FROM StudentDailyStatusEntity s WHERE s.next_day_ln = true")
    fun countNextDayLunch(): Int

    @Query("SELECT COUNT(s) FROM StudentDailyStatusEntity s WHERE s.next_day_dn = true")
    fun countNextDayDinner(): Int


    @Query("SELECT s.student.gender, COUNT(s) FROM StudentDailyStatusEntity s WHERE s.next_day_bf = true GROUP BY s.student.gender")
    fun countNextDayBreakfastByGender(): List<Array<Any>>

    @Query("SELECT s.student.gender, COUNT(s) FROM StudentDailyStatusEntity s WHERE s.next_day_ln = true GROUP BY s.student.gender")
    fun countNextDayLunchByGender(): List<Array<Any>>

    @Query("SELECT s.student.gender, COUNT(s) FROM StudentDailyStatusEntity s WHERE s.next_day_dn = true GROUP BY s.student.gender")
    fun countNextDayDinnerByGender(): List<Array<Any>>


    @Query("SELECT s.student.gender, COUNT(s) FROM StudentDailyStatusEntity s WHERE s.next_day_bf = true AND s.isVerified = true AND (s.student.attendance = true OR s.student.id IN :back) AND s.student.id NOT IN :away GROUP BY s.student.gender")
    fun countVerifiedNextDayBreakfastByGender(@Param("away") away: Collection<String>, @Param("back") back: Collection<String>): List<Array<Any>>

    @Query("SELECT s.student.gender, COUNT(s) FROM StudentDailyStatusEntity s WHERE s.next_day_ln = true AND s.isVerified = true AND (s.student.attendance = true OR s.student.id IN :back) AND s.student.id NOT IN :away GROUP BY s.student.gender")
    fun countVerifiedNextDayLunchByGender(@Param("away") away: Collection<String>, @Param("back") back: Collection<String>): List<Array<Any>>

    @Query("SELECT s.student.gender, COUNT(s) FROM StudentDailyStatusEntity s WHERE s.next_day_dn = true AND s.isVerified = true AND (s.student.attendance = true OR s.student.id IN :back) AND s.student.id NOT IN :away GROUP BY s.student.gender")
    fun countVerifiedNextDayDinnerByGender(@Param("away") away: Collection<String>, @Param("back") back: Collection<String>): List<Array<Any>>

    @Query("SELECT COUNT(s) FROM StudentDailyStatusEntity s WHERE s.isVerified = false")
    fun countUnverified(): Long

    @Query(
        """
        SELECT 
          s.student.gender,
          SUM(CASE WHEN s.next_day_bf = true THEN 1 ELSE 0 END),
          SUM(CASE WHEN s.next_day_ln = true THEN 1 ELSE 0 END),
          SUM(CASE WHEN s.next_day_dn = true THEN 1 ELSE 0 END),
          SUM(CASE WHEN s.next_day_bf = true AND s.isVerified = true THEN 1 ELSE 0 END),
          SUM(CASE WHEN s.next_day_ln = true AND s.isVerified = true THEN 1 ELSE 0 END),
          SUM(CASE WHEN s.next_day_dn = true AND s.isVerified = true THEN 1 ELSE 0 END),
          SUM(CASE WHEN s.isVerified = false THEN 1 ELSE 0 END)
        FROM StudentDailyStatusEntity s
        WHERE (s.student.attendance = true OR s.student.id IN :back) AND s.student.id NOT IN :away
        GROUP BY s.student.gender
        """
    )
    fun getTomorrowAggregatedStatsByGender(@Param("away") away: Collection<String>, @Param("back") back: Collection<String>): List<Array<Any>>

    @Modifying
    @Query(
        value = "UPDATE student_daily_status s SET next_day_bf = COALESCE((w.meal_preferences->'monday'->>'breakfast')::boolean, false), next_day_ln = COALESCE((w.meal_preferences->'monday'->>'lunch')::boolean, false), next_day_dn = COALESCE((w.meal_preferences->'monday'->>'dinner')::boolean, false), version = version + 1 FROM weekly_diet_plans w WHERE s.student_id = w.student_id",
        nativeQuery = true
    )
    fun resetToMonday()

    @Modifying
    @Query(
        value = "UPDATE student_daily_status s SET next_day_bf = COALESCE((w.meal_preferences->'tuesday'->>'breakfast')::boolean, false), next_day_ln = COALESCE((w.meal_preferences->'tuesday'->>'lunch')::boolean, false), next_day_dn = COALESCE((w.meal_preferences->'tuesday'->>'dinner')::boolean, false), version = version + 1 FROM weekly_diet_plans w WHERE s.student_id = w.student_id",
        nativeQuery = true
    )
    fun resetToTuesday()

    @Modifying
    @Query(
        value = "UPDATE student_daily_status s SET next_day_bf = COALESCE((w.meal_preferences->'wednesday'->>'breakfast')::boolean, false), next_day_ln = COALESCE((w.meal_preferences->'wednesday'->>'lunch')::boolean, false), next_day_dn = COALESCE((w.meal_preferences->'wednesday'->>'dinner')::boolean, false), version = version + 1 FROM weekly_diet_plans w WHERE s.student_id = w.student_id",
        nativeQuery = true
    )
    fun resetToWednesday()

    @Modifying
    @Query(
        value = "UPDATE student_daily_status s SET next_day_bf = COALESCE((w.meal_preferences->'thursday'->>'breakfast')::boolean, false), next_day_ln = COALESCE((w.meal_preferences->'thursday'->>'lunch')::boolean, false), next_day_dn = COALESCE((w.meal_preferences->'thursday'->>'dinner')::boolean, false), version = version + 1 FROM weekly_diet_plans w WHERE s.student_id = w.student_id",
        nativeQuery = true
    )
    fun resetToThursday()

    @Modifying
    @Query(
        value = "UPDATE student_daily_status s SET next_day_bf = COALESCE((w.meal_preferences->'friday'->>'breakfast')::boolean, false), next_day_ln = COALESCE((w.meal_preferences->'friday'->>'lunch')::boolean, false), next_day_dn = COALESCE((w.meal_preferences->'friday'->>'dinner')::boolean, false), version = version + 1 FROM weekly_diet_plans w WHERE s.student_id = w.student_id",
        nativeQuery = true
    )
    fun resetToFriday()

    @Modifying
    @Query(
        value = "UPDATE student_daily_status s SET next_day_bf = COALESCE((w.meal_preferences->'saturday'->>'breakfast')::boolean, false), next_day_ln = COALESCE((w.meal_preferences->'saturday'->>'lunch')::boolean, false), next_day_dn = COALESCE((w.meal_preferences->'saturday'->>'dinner')::boolean, false), version = version + 1 FROM weekly_diet_plans w WHERE s.student_id = w.student_id",
        nativeQuery = true
    )
    fun resetToSaturday()

    @Modifying
    @Query(
        value = "UPDATE student_daily_status s SET next_day_bf = COALESCE((w.meal_preferences->'sunday'->>'breakfast')::boolean, false), next_day_ln = COALESCE((w.meal_preferences->'sunday'->>'lunch')::boolean, false), next_day_dn = COALESCE((w.meal_preferences->'sunday'->>'dinner')::boolean, false), version = version + 1 FROM weekly_diet_plans w WHERE s.student_id = w.student_id",
        nativeQuery = true
    )
    fun resetToSunday()

    @Modifying
    @Query("UPDATE StudentDailyStatusEntity s SET s.isVerified = false")
    fun resetIsVerified()
}
