package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.StudentTokenHistoryEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.time.LocalDate

@Repository
interface StudentTokenHistoryRepository : JpaRepository<StudentTokenHistoryEntity, Long> {
    fun findByDateBetween(startDate: LocalDate, endDate: LocalDate): List<StudentTokenHistoryEntity>
}
