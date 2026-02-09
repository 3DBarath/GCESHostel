package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.StudentEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query

interface StudentRepository : JpaRepository<StudentEntity, String> {

    @Query("SELECT s.fcmToken FROM StudentEntity s WHERE s.fcmToken IS NOT NULL AND s.attendance = true")
    fun findAllPresentStudentTokens(): List<String>

    @Query("SELECT s.fcmToken FROM StudentEntity s WHERE s.admin_level <> 'NONE'")
    fun findAllAdminTokens(): List<String>

    @Query(
        """
        SELECT s.fcmToken FROM StudentEntity s 
        WHERE s.fcmToken IS NOT NULL 
        AND s.attendance = true 
        AND s.id NOT IN (
            SELECT d.student.id FROM StudentDailyStatusEntity d WHERE d.isVerified = true
        )
    """
    )
    fun findUnverifiedPresentTokens(): List<String>


    @Query("""
        SELECT s.gender, 
               SUM(CASE WHEN w.mon_bf = true THEN 1 ELSE 0 END),
               SUM(CASE WHEN w.mon_ln = true THEN 1 ELSE 0 END),
               SUM(CASE WHEN w.mon_dn = true THEN 1 ELSE 0 END),
               COUNT(s)
        FROM StudentEntity s 
        JOIN WeeklyDietPlanEntity w ON s.id = w.id
        WHERE s.id NOT IN (
            SELECT d.student.id FROM StudentDailyStatusEntity d 
            WHERE d.isVerified = true
        )
        AND s.attendance = true
        GROUP BY s.gender
    """)
    fun countUnverifiedDefaultsMonday(): List<Array<Any>>

    @Query("""
        SELECT s.gender, 
               SUM(CASE WHEN w.tue_bf = true THEN 1 ELSE 0 END),
               SUM(CASE WHEN w.tue_ln = true THEN 1 ELSE 0 END),
               SUM(CASE WHEN w.tue_dn = true THEN 1 ELSE 0 END),
               COUNT(s)
        FROM StudentEntity s 
        JOIN WeeklyDietPlanEntity w ON s.id = w.id
        WHERE s.id NOT IN (
            SELECT d.student.id FROM StudentDailyStatusEntity d 
            WHERE d.isVerified = true
        )
        AND s.attendance = true
        GROUP BY s.gender
    """)
    fun countUnverifiedDefaultsTuesday(): List<Array<Any>>

    @Query("""
        SELECT s.gender, 
               SUM(CASE WHEN w.wed_bf = true THEN 1 ELSE 0 END),
               SUM(CASE WHEN w.wed_ln = true THEN 1 ELSE 0 END),
               SUM(CASE WHEN w.wed_dn = true THEN 1 ELSE 0 END),
               COUNT(s)
        FROM StudentEntity s 
        JOIN WeeklyDietPlanEntity w ON s.id = w.id
        WHERE s.id NOT IN (
            SELECT d.student.id FROM StudentDailyStatusEntity d 
            WHERE d.isVerified = true
        )
        AND s.attendance = true
        GROUP BY s.gender
    """)
    fun countUnverifiedDefaultsWednesday(): List<Array<Any>>

    @Query("""
        SELECT s.gender, 
               SUM(CASE WHEN w.thu_bf = true THEN 1 ELSE 0 END),
               SUM(CASE WHEN w.thu_ln = true THEN 1 ELSE 0 END),
               SUM(CASE WHEN w.thu_dn = true THEN 1 ELSE 0 END),
               COUNT(s)
        FROM StudentEntity s 
        JOIN WeeklyDietPlanEntity w ON s.id = w.id
        WHERE s.id NOT IN (
            SELECT d.student.id FROM StudentDailyStatusEntity d 
            WHERE d.isVerified = true
        )
        AND s.attendance = true
        GROUP BY s.gender
    """)
    fun countUnverifiedDefaultsThursday(): List<Array<Any>>

    @Query("""
        SELECT s.gender, 
               SUM(CASE WHEN w.fri_bf = true THEN 1 ELSE 0 END),
               SUM(CASE WHEN w.fri_ln = true THEN 1 ELSE 0 END),
               SUM(CASE WHEN w.fri_dn = true THEN 1 ELSE 0 END),
               COUNT(s)
        FROM StudentEntity s 
        JOIN WeeklyDietPlanEntity w ON s.id = w.id
        WHERE s.id NOT IN (
            SELECT d.student.id FROM StudentDailyStatusEntity d 
            WHERE d.isVerified = true
        )
        AND s.attendance = true
        GROUP BY s.gender
    """)
    fun countUnverifiedDefaultsFriday(): List<Array<Any>>

    @Query("""
        SELECT s.gender, 
               SUM(CASE WHEN w.sat_bf = true THEN 1 ELSE 0 END),
               SUM(CASE WHEN w.sat_ln = true THEN 1 ELSE 0 END),
               SUM(CASE WHEN w.sat_dn = true THEN 1 ELSE 0 END),
               COUNT(s)
        FROM StudentEntity s 
        JOIN WeeklyDietPlanEntity w ON s.id = w.id
        WHERE s.id NOT IN (
            SELECT d.student.id FROM StudentDailyStatusEntity d 
            WHERE d.isVerified = true
        )
        AND s.attendance = true
        GROUP BY s.gender
    """)
    fun countUnverifiedDefaultsSaturday(): List<Array<Any>>

    @Query("""
        SELECT s.gender, 
               SUM(CASE WHEN w.sun_bf = true THEN 1 ELSE 0 END),
               SUM(CASE WHEN w.sun_ln = true THEN 1 ELSE 0 END),
               SUM(CASE WHEN w.sun_dn = true THEN 1 ELSE 0 END),
               COUNT(s)
        FROM StudentEntity s 
        JOIN WeeklyDietPlanEntity w ON s.id = w.id
        WHERE s.id NOT IN (
            SELECT d.student.id FROM StudentDailyStatusEntity d 
            WHERE d.isVerified = true
        )
        AND s.attendance = true
        GROUP BY s.gender
    """)
    fun countUnverifiedDefaultsSunday(): List<Array<Any>>

    // Student Counts for Promotion Feature
    @Query("SELECT s.year, COUNT(s) FROM StudentEntity s WHERE s.dept = :dept AND s.gender = :gender AND s.admin_level = 'NONE' GROUP BY s.year")
    fun countByYearDeptGender(dept: String, gender: String): List<Array<Any>>

    @Query("SELECT s.year, COUNT(s) FROM StudentEntity s WHERE s.gender = :gender AND s.admin_level = 'NONE' GROUP BY s.year")
    fun countByYearGender(gender: String): List<Array<Any>>

    @Query("SELECT COUNT(s) FROM StudentEntity s WHERE s.year = :year AND s.dept = :dept AND s.gender = :gender AND s.admin_level = 'NONE'")
    fun countStudentsInYear(year: Int, dept: String, gender: String): Long

    @Query("SELECT COUNT(s) FROM StudentEntity s WHERE s.year = :year AND s.gender = :gender AND s.admin_level = 'NONE'")
    fun countStudentsInYearGlobal(year: Int, gender: String): Long

    // Admin Transfer
    @Query("SELECT s FROM StudentEntity s WHERE s.id = :id AND s.gender = :gender")
    fun findByIdAndGender(id: String, gender: String): StudentEntity?

}