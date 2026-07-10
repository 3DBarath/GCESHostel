package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.DailyMessStatsEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.time.LocalDate

@Repository
interface DailyMessStatsRepository : JpaRepository<DailyMessStatsEntity, LocalDate> {
    fun existsByDate(date: LocalDate): Boolean

    @org.springframework.data.jpa.repository.Query("SELECT d.date FROM DailyMessStatsEntity d ORDER BY d.date DESC")
    fun findAllDatesOrderedDesc(): List<LocalDate>
}
