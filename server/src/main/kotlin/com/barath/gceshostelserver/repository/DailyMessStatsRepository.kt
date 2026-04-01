package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.DailyMessStatsEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.time.LocalDate

@Repository
interface DailyMessStatsRepository : JpaRepository<DailyMessStatsEntity, LocalDate> {
    fun existsByDate(date: LocalDate): Boolean
}
