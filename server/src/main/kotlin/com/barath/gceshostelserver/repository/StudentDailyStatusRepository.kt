package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.StudentDailyStatusEntity
import com.barath.gceshostelserver.data.entity.StudentEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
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

    // TOTALS (Verified + Auto)
    @Query("SELECT s.student.gender, COUNT(s) FROM StudentDailyStatusEntity s WHERE s.next_day_bf = true GROUP BY s.student.gender")
    fun countNextDayBreakfastByGender(): List<Array<Any>>

    @Query("SELECT s.student.gender, COUNT(s) FROM StudentDailyStatusEntity s WHERE s.next_day_ln = true GROUP BY s.student.gender")
    fun countNextDayLunchByGender(): List<Array<Any>>

    @Query("SELECT s.student.gender, COUNT(s) FROM StudentDailyStatusEntity s WHERE s.next_day_dn = true GROUP BY s.student.gender")
    fun countNextDayDinnerByGender(): List<Array<Any>>

    // VERIFIED ONLY (Active Votes)
    @Query("SELECT s.student.gender, COUNT(s) FROM StudentDailyStatusEntity s WHERE s.next_day_bf = true AND s.isVerified = true GROUP BY s.student.gender")
    fun countVerifiedNextDayBreakfastByGender(): List<Array<Any>>

    @Query("SELECT s.student.gender, COUNT(s) FROM StudentDailyStatusEntity s WHERE s.next_day_ln = true AND s.isVerified = true GROUP BY s.student.gender")
    fun countVerifiedNextDayLunchByGender(): List<Array<Any>>

    @Query("SELECT s.student.gender, COUNT(s) FROM StudentDailyStatusEntity s WHERE s.next_day_dn = true AND s.isVerified = true GROUP BY s.student.gender")
    fun countVerifiedNextDayDinnerByGender(): List<Array<Any>>

    @Query("SELECT COUNT(s) FROM StudentDailyStatusEntity s WHERE s.isVerified = false")
    fun countUnverified(): Long

    @Modifying
    @Query(
        value = "UPDATE student_daily_status s SET next_day_bf = w.mon_bf, next_day_ln = w.mon_ln, next_day_dn = w.mon_dn FROM weekly_diet_plans w WHERE s.student_id = w.student_id",
        nativeQuery = true
    )
    fun resetToMonday()

    @Modifying
    @Query(
        value = "UPDATE student_daily_status s SET next_day_bf = w.tue_bf, next_day_ln = w.tue_ln, next_day_dn = w.tue_dn FROM weekly_diet_plans w WHERE s.student_id = w.student_id",
        nativeQuery = true
    )
    fun resetToTuesday()

    @Modifying
    @Query(
        value = "UPDATE student_daily_status s SET next_day_bf = w.wed_bf, next_day_ln = w.wed_ln, next_day_dn = w.wed_dn FROM weekly_diet_plans w WHERE s.student_id = w.student_id",
        nativeQuery = true
    )
    fun resetToWednesday()

    @Modifying
    @Query(
        value = "UPDATE student_daily_status s SET next_day_bf = w.thu_bf, next_day_ln = w.thu_ln, next_day_dn = w.thu_dn FROM weekly_diet_plans w WHERE s.student_id = w.student_id",
        nativeQuery = true
    )
    fun resetToThursday()

    @Modifying
    @Query(
        value = "UPDATE student_daily_status s SET next_day_bf = w.fri_bf, next_day_ln = w.fri_ln, next_day_dn = w.fri_dn FROM weekly_diet_plans w WHERE s.student_id = w.student_id",
        nativeQuery = true
    )
    fun resetToFriday()

    @Modifying
    @Query(
        value = "UPDATE student_daily_status s SET next_day_bf = w.sat_bf, next_day_ln = w.sat_ln, next_day_dn = w.sat_dn FROM weekly_diet_plans w WHERE s.student_id = w.student_id",
        nativeQuery = true
    )
    fun resetToSaturday()

    @Modifying
    @Query(
        value = "UPDATE student_daily_status s SET next_day_bf = w.sun_bf, next_day_ln = w.sun_ln, next_day_dn = w.sun_dn FROM weekly_diet_plans w WHERE s.student_id = w.student_id",
        nativeQuery = true
    )
    fun resetToSunday()

    @Modifying
    @Query("UPDATE StudentDailyStatusEntity s SET s.isVerified = false")
    fun resetIsVerified()
}
