package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.DailyConfirmationTrackerEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.time.LocalDate

@Repository
interface DailyConfirmationRepository : JpaRepository<DailyConfirmationTrackerEntity, String> {
    fun findByUserIdAndConfirmationDate(userId: String, date: LocalDate): DailyConfirmationTrackerEntity?
}
