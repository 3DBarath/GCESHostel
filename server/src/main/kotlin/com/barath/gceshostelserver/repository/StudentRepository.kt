package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.StudentEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface StudentRepository : JpaRepository<StudentEntity, String> {

    @Query("SELECT s.fcmToken FROM StudentEntity s WHERE s.fcmToken IS NOT NULL AND s.attendance = true AND s.isEnabled = true AND EXISTS (SELECT se FROM SessionEntity se WHERE se.userId = s.id AND se.isActive = true)")
    fun findAllPresentStudentTokens(): List<String>

    @Query(
        """
        SELECT u.fcm_token FROM users u
        JOIN students s ON u.id = s.user_id
        JOIN weekly_diet_plans w ON s.user_id = w.student_id
        WHERE s.attendance = true AND u.fcm_token IS NOT NULL
        AND u.is_enabled = true
        AND EXISTS (SELECT 1 FROM user_sessions us WHERE us.user_id = u.id AND us.is_active = true)
        AND u.id NOT IN (:away)
        AND COALESCE((w.meal_preferences -> :day ->> :meal)::boolean, false) = true
        """, nativeQuery = true
    )
    fun findOptedInMealTokens(@Param("day") day: String, @Param("meal") meal: String, @Param("away") away: Collection<String>): List<String>


    @Query("SELECT s.fcmToken FROM StudentEntity s WHERE s.role <> 'NONE'")
    fun findAllAdminTokens(): List<String>

    @Query(
        """
        SELECT s.fcmToken FROM StudentEntity s 
        LEFT JOIN StudentDailyStatusEntity d ON s.id = d.student.id AND d.isVerified = true
        WHERE s.fcmToken IS NOT NULL 
        AND (s.attendance = true OR s.id IN :back) AND s.id NOT IN :away
        AND s.isEnabled = true
        AND d.student.id IS NULL
        AND EXISTS (SELECT se FROM SessionEntity se WHERE se.userId = s.id AND se.isActive = true)
    """
    )
    fun findUnverifiedPresentTokens(@Param("away") away: Collection<String>, @Param("back") back: Collection<String>): List<String>


    @Query(
        """
        SELECT s.gender, 
               SUM(CASE WHEN (w.meal_preferences->'monday'->>'breakfast')::boolean = true THEN 1 ELSE 0 END),
               SUM(CASE WHEN (w.meal_preferences->'monday'->>'lunch')::boolean = true THEN 1 ELSE 0 END),
               SUM(CASE WHEN (w.meal_preferences->'monday'->>'dinner')::boolean = true THEN 1 ELSE 0 END),
               COUNT(s)
        FROM students s 
        JOIN weekly_diet_plans w ON s.user_id = w.student_id
        LEFT JOIN student_daily_status d ON s.user_id = d.student_id AND d.is_verified = true
        WHERE d.student_id IS NULL
        AND (s.attendance = true OR s.user_id IN (:back)) AND s.user_id NOT IN (:away)
        GROUP BY s.gender
    """, nativeQuery = true
    )
    fun countUnverifiedDefaultsMonday(@Param("away") away: Collection<String>, @Param("back") back: Collection<String>): List<Array<Any>>

    @Query(
        """
        SELECT s.gender, 
               SUM(CASE WHEN (w.meal_preferences->'tuesday'->>'breakfast')::boolean = true THEN 1 ELSE 0 END),
               SUM(CASE WHEN (w.meal_preferences->'tuesday'->>'lunch')::boolean = true THEN 1 ELSE 0 END),
               SUM(CASE WHEN (w.meal_preferences->'tuesday'->>'dinner')::boolean = true THEN 1 ELSE 0 END),
               COUNT(s)
        FROM students s 
        JOIN weekly_diet_plans w ON s.user_id = w.student_id
        LEFT JOIN student_daily_status d ON s.user_id = d.student_id AND d.is_verified = true
        WHERE d.student_id IS NULL
        AND (s.attendance = true OR s.user_id IN (:back)) AND s.user_id NOT IN (:away)
        GROUP BY s.gender
    """, nativeQuery = true
    )
    fun countUnverifiedDefaultsTuesday(@Param("away") away: Collection<String>, @Param("back") back: Collection<String>): List<Array<Any>>

    @Query(
        """
        SELECT s.gender, 
               SUM(CASE WHEN (w.meal_preferences->'wednesday'->>'breakfast')::boolean = true THEN 1 ELSE 0 END),
               SUM(CASE WHEN (w.meal_preferences->'wednesday'->>'lunch')::boolean = true THEN 1 ELSE 0 END),
               SUM(CASE WHEN (w.meal_preferences->'wednesday'->>'dinner')::boolean = true THEN 1 ELSE 0 END),
               COUNT(s)
        FROM students s 
        JOIN weekly_diet_plans w ON s.user_id = w.student_id
        LEFT JOIN student_daily_status d ON s.user_id = d.student_id AND d.is_verified = true
        WHERE d.student_id IS NULL
        AND (s.attendance = true OR s.user_id IN (:back)) AND s.user_id NOT IN (:away)
        GROUP BY s.gender
    """, nativeQuery = true
    )
    fun countUnverifiedDefaultsWednesday(@Param("away") away: Collection<String>, @Param("back") back: Collection<String>): List<Array<Any>>

    @Query(
        """
        SELECT s.gender, 
               SUM(CASE WHEN (w.meal_preferences->'thursday'->>'breakfast')::boolean = true THEN 1 ELSE 0 END),
               SUM(CASE WHEN (w.meal_preferences->'thursday'->>'lunch')::boolean = true THEN 1 ELSE 0 END),
               SUM(CASE WHEN (w.meal_preferences->'thursday'->>'dinner')::boolean = true THEN 1 ELSE 0 END),
               COUNT(s)
        FROM students s 
        JOIN weekly_diet_plans w ON s.user_id = w.student_id
        LEFT JOIN student_daily_status d ON s.user_id = d.student_id AND d.is_verified = true
        WHERE d.student_id IS NULL
        AND (s.attendance = true OR s.user_id IN (:back)) AND s.user_id NOT IN (:away)
        GROUP BY s.gender
    """, nativeQuery = true
    )
    fun countUnverifiedDefaultsThursday(@Param("away") away: Collection<String>, @Param("back") back: Collection<String>): List<Array<Any>>

    @Query(
        """
        SELECT s.gender, 
               SUM(CASE WHEN (w.meal_preferences->'friday'->>'breakfast')::boolean = true THEN 1 ELSE 0 END),
               SUM(CASE WHEN (w.meal_preferences->'friday'->>'lunch')::boolean = true THEN 1 ELSE 0 END),
               SUM(CASE WHEN (w.meal_preferences->'friday'->>'dinner')::boolean = true THEN 1 ELSE 0 END),
               COUNT(s)
        FROM students s 
        JOIN weekly_diet_plans w ON s.user_id = w.student_id
        LEFT JOIN student_daily_status d ON s.user_id = d.student_id AND d.is_verified = true
        WHERE d.student_id IS NULL
        AND (s.attendance = true OR s.user_id IN (:back)) AND s.user_id NOT IN (:away)
        GROUP BY s.gender
    """, nativeQuery = true
    )
    fun countUnverifiedDefaultsFriday(@Param("away") away: Collection<String>, @Param("back") back: Collection<String>): List<Array<Any>>

    @Query(
        """
        SELECT s.gender, 
               SUM(CASE WHEN (w.meal_preferences->'saturday'->>'breakfast')::boolean = true THEN 1 ELSE 0 END),
               SUM(CASE WHEN (w.meal_preferences->'saturday'->>'lunch')::boolean = true THEN 1 ELSE 0 END),
               SUM(CASE WHEN (w.meal_preferences->'saturday'->>'dinner')::boolean = true THEN 1 ELSE 0 END),
               COUNT(s)
        FROM students s 
        JOIN weekly_diet_plans w ON s.user_id = w.student_id
        LEFT JOIN student_daily_status d ON s.user_id = d.student_id AND d.is_verified = true
        WHERE d.student_id IS NULL
        AND (s.attendance = true OR s.user_id IN (:back)) AND s.user_id NOT IN (:away)
        GROUP BY s.gender
    """, nativeQuery = true
    )
    fun countUnverifiedDefaultsSaturday(@Param("away") away: Collection<String>, @Param("back") back: Collection<String>): List<Array<Any>>

    @Query(
        """
        SELECT s.gender, 
               SUM(CASE WHEN (w.meal_preferences->'sunday'->>'breakfast')::boolean = true THEN 1 ELSE 0 END),
               SUM(CASE WHEN (w.meal_preferences->'sunday'->>'lunch')::boolean = true THEN 1 ELSE 0 END),
               SUM(CASE WHEN (w.meal_preferences->'sunday'->>'dinner')::boolean = true THEN 1 ELSE 0 END),
               COUNT(s)
        FROM students s 
        JOIN weekly_diet_plans w ON s.user_id = w.student_id
        LEFT JOIN student_daily_status d ON s.user_id = d.student_id AND d.is_verified = true
        WHERE d.student_id IS NULL
        AND (s.attendance = true OR s.user_id IN (:back)) AND s.user_id NOT IN (:away)
        GROUP BY s.gender
    """, nativeQuery = true
    )
    fun countUnverifiedDefaultsSunday(@Param("away") away: Collection<String>, @Param("back") back: Collection<String>): List<Array<Any>>


    @Query("SELECT s.year, COUNT(s) FROM StudentEntity s WHERE s.dept = :dept AND s.gender = :gender AND s.year > 0 GROUP BY s.year")
    fun countByYearDeptGender(dept: String, gender: String): List<Array<Any>>

    @Query("SELECT s.year, COUNT(s) FROM StudentEntity s WHERE s.gender = :gender AND s.year > 0 GROUP BY s.year")
    fun countByYearGender(gender: String): List<Array<Any>>

    @Query("SELECT s.year, COUNT(s) FROM StudentEntity s WHERE s.dept = :dept AND s.year > 0 GROUP BY s.year")
    fun countByYearDept(dept: String): List<Array<Any>>

    @Query("SELECT s.year, COUNT(s) FROM StudentEntity s WHERE s.year > 0 GROUP BY s.year")
    fun countByYear(): List<Array<Any>>

    @Query("SELECT COUNT(s) FROM StudentEntity s WHERE s.year = :year AND s.dept = :dept AND s.gender = :gender")
    fun countStudentsInYear(year: Int, dept: String, gender: String): Long

    @Query("SELECT COUNT(s) FROM StudentEntity s WHERE s.year = :year AND s.gender = :gender")
    fun countStudentsInYearGlobal(year: Int, gender: String): Long


    @Query("SELECT s FROM StudentEntity s WHERE s.id = :id AND s.gender = :gender")
    fun findByIdAndGender(id: String, gender: String): StudentEntity?


    @Query("SELECT s.id FROM StudentEntity s WHERE s.year = :year AND s.gender = :gender")
    fun findStudentIdsForPromotionGlobal(year: Int, gender: String): List<String>

    @Query("SELECT s.id FROM StudentEntity s WHERE s.year = :year AND s.gender = :gender AND s.dept = :dept")
    fun findStudentIdsForPromotionByDept(year: Int, gender: String, dept: String): List<String>

    @Query("SELECT s.fcmToken FROM StudentEntity s WHERE s.id IN :ids AND s.fcmToken IS NOT NULL")
    fun findTokensByUserIds(ids: List<String>): List<String>

    @Query("SELECT s.id FROM StudentEntity s WHERE s.year = :year")
    fun findStudentIdsForPromotionGlobal(year: Int): List<String>

    @Query("SELECT s.id FROM StudentEntity s WHERE s.year = :year AND s.dept = :dept")
    fun findStudentIdsForPromotionByDept(year: Int, dept: String): List<String>

    @org.springframework.data.jpa.repository.Modifying
    @Query("UPDATE StudentEntity s SET s.year = :toYear WHERE s.year = :fromYear AND s.gender = :gender")
    fun bulkPromoteStudentsGlobal(fromYear: Int, toYear: Int, gender: String): Int

    @org.springframework.data.jpa.repository.Modifying
    @Query("UPDATE StudentEntity s SET s.year = :toYear WHERE s.year = :fromYear AND s.gender = :gender AND s.dept = :dept")
    fun bulkPromoteStudentsByDept(fromYear: Int, toYear: Int, gender: String, dept: String): Int

    @org.springframework.data.jpa.repository.Modifying
    @Query("UPDATE StudentEntity s SET s.year = :toYear WHERE s.year = :fromYear")
    fun bulkPromoteStudentsGlobal(fromYear: Int, toYear: Int): Int

    @org.springframework.data.jpa.repository.Modifying
    @Query("UPDATE StudentEntity s SET s.year = :toYear WHERE s.year = :fromYear AND s.dept = :dept")
    fun bulkPromoteStudentsByDept(fromYear: Int, toYear: Int, dept: String): Int

    /** Lightweight — returns student IDs matching the given filters without locking */
    @Query("SELECT s.id FROM StudentEntity s WHERE (:dept IS NULL OR s.dept = :dept) AND (:year IS NULL OR s.year = :year) AND (:gender IS NULL OR s.gender = :gender) AND s.year > 0")
    fun findStudentIdsForBulkDelete(
        @Param("gender") gender: String?,
        @Param("dept") dept: String?,
        @Param("year") year: Int?
    ): List<String>
}