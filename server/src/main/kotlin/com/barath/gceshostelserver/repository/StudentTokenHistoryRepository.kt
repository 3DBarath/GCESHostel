package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.StudentTokenHistoryEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.time.LocalDate

@Repository
interface StudentTokenHistoryRepository : JpaRepository<StudentTokenHistoryEntity, Long> {
    fun findByDateBetween(startDate: LocalDate, endDate: LocalDate): List<StudentTokenHistoryEntity>

    @Query("""
        SELECT s.gender, s.year, s.dept, sth.tokenName
        FROM StudentTokenHistoryEntity sth
        JOIN StudentEntity s ON s.id = sth.studentId
        WHERE sth.date = :date
          AND s.year > 0
    """)
    fun findTokenDetailsByDate(@Param("date") date: LocalDate): List<Array<Any>>

    @Query("""
        SELECT u.rollNumber, u.name, sth.tokenName, COUNT(sth)
        FROM StudentTokenHistoryEntity sth
        JOIN UserEntity u ON u.id = sth.studentId
        JOIN StudentEntity s ON s.id = sth.studentId
        WHERE sth.date BETWEEN :start AND :end
          AND (:gender = '' OR UPPER(s.gender) = UPPER(:gender))
        GROUP BY sth.studentId, u.studentNumber, u.rollNumber, u.name, sth.tokenName
        ORDER BY u.rollNumber
    """)
    fun findMonthlyTokenConsumption(
        @Param("start") start: LocalDate,
        @Param("end") end: LocalDate,
        @Param("gender") gender: String
    ): List<Array<Any>>

    /**
     * Tokens per student and type in a range, with the student's year, department
     * and gender; [studyYear] 0 and blank [dept] mean every year and department.
     */
    @Query("""
        SELECT sth.studentId, COALESCE(u.studentNumber, CAST(u.rollNumber AS string)), u.name, s.year, s.dept, s.gender, sth.tokenName, COUNT(sth)
        FROM StudentTokenHistoryEntity sth
        JOIN UserEntity u ON u.id = sth.studentId
        JOIN StudentEntity s ON s.id = sth.studentId
        WHERE sth.date BETWEEN :start AND :end
          AND (:gender = '' OR UPPER(s.gender) = UPPER(:gender))
          AND (:studyYear = 0 OR s.year = :studyYear)
          AND (:dept = '' OR UPPER(TRIM(s.dept)) = UPPER(:dept))
        GROUP BY sth.studentId, u.studentNumber, u.rollNumber, u.name, s.year, s.dept, s.gender, sth.tokenName
    """)
    fun findMonthlyTokenConsumptionDetailed(
        @Param("start") start: LocalDate,
        @Param("end") end: LocalDate,
        @Param("gender") gender: String,
        @Param("studyYear") studyYear: Int,
        @Param("dept") dept: String
    ): List<Array<Any?>>

    @Query("""
        SELECT DISTINCT sth.tokenName
        FROM StudentTokenHistoryEntity sth
        JOIN StudentEntity s ON s.id = sth.studentId
        WHERE sth.date BETWEEN :start AND :end
          AND (:gender = '' OR UPPER(s.gender) = UPPER(:gender))
        ORDER BY sth.tokenName
    """)
    fun findDistinctTokenNamesInRange(
        @Param("start") start: LocalDate,
        @Param("end") end: LocalDate,
        @Param("gender") gender: String
    ): List<String>

    @Query(
        value = """
        SELECT u.name, COALESCE(u.student_number, CAST(u.register_number AS text))
        FROM users u
        JOIN student_token_history sth ON u.id = sth.student_id
        JOIN students s ON u.id = s.user_id
        WHERE sth.date = :date
          AND (:year = 0 OR s.year = :year)
          AND (:dept = '' OR :dept IS NULL OR s.dept = :dept)
          AND (:gender = '' OR :gender IS NULL OR UPPER(s.gender) = UPPER(:gender))
          AND sth.token_name = :tokenName
        GROUP BY u.name, u.register_number, u.student_number
        ORDER BY u.register_number ASC NULLS LAST, u.name ASC
    """,
        nativeQuery = true
    )
    fun findHistoricalTokenSubscribers(
        @Param("date") date: LocalDate,
        @Param("year") year: Int,
        @Param("dept") dept: String,
        @Param("gender") gender: String,
        @Param("tokenName") tokenName: String
    ): List<Array<Any?>>
}
