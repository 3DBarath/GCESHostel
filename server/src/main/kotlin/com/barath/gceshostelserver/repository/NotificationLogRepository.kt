package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.NotificationLogEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.time.LocalDate

@Repository
interface NotificationLogRepository : JpaRepository<NotificationLogEntity, Long> {
    fun existsByNotificationTypeAndReferenceDate(notificationType: String, referenceDate: LocalDate): Boolean
}
