package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.entity.DailySystemStats
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.time.LocalDate

@Repository
interface DailySystemStatsRepository : JpaRepository<DailySystemStats, LocalDate>
