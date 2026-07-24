package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.DailyMessStatsEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.time.LocalDate

@Repository
interface DailyMessStatsRepository : JpaRepository<DailyMessStatsEntity, LocalDate> {
    fun existsByDate(date: LocalDate): Boolean

    @Query("SELECT d.date FROM DailyMessStatsEntity d ORDER BY d.date DESC")
    fun findAllDatesOrderedDesc(): List<LocalDate>

    @Query("SELECT d FROM DailyMessStatsEntity d WHERE d.date BETWEEN :start AND :end ORDER BY d.date")
    fun findByDateRange(@Param("start") start: LocalDate, @Param("end") end: LocalDate): List<DailyMessStatsEntity>
}
