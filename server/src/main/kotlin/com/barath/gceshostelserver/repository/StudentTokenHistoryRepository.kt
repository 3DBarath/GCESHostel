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
        SELECT sth.studentId, u.name, sth.tokenName, COUNT(sth)
        FROM StudentTokenHistoryEntity sth
        JOIN UserEntity u ON u.id = sth.studentId
        WHERE sth.date BETWEEN :start AND :end
        GROUP BY sth.studentId, u.name, sth.tokenName
        ORDER BY sth.studentId
    """)
    fun findMonthlyTokenConsumption(
        @Param("start") start: LocalDate,
        @Param("end") end: LocalDate
    ): List<Array<Any>>

    @Query("""
        SELECT DISTINCT sth.tokenName
        FROM StudentTokenHistoryEntity sth
        WHERE sth.date BETWEEN :start AND :end
        ORDER BY sth.tokenName
    """)
    fun findDistinctTokenNamesInRange(
        @Param("start") start: LocalDate,
        @Param("end") end: LocalDate
    ): List<String>
}
