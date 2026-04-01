package com.barath.gceshostelserver.data.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.LocalDate
import java.time.LocalDateTime

@Entity
@Table(name = "notification_log")
class NotificationLogEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,

    @Column(name = "notification_type", nullable = false, length = 100)
    val notificationType: String,

    @Column(name = "reference_date", nullable = false)
    val referenceDate: LocalDate,

    @Column(name = "sent_at", nullable = false, updatable = false)
    val sentAt: LocalDateTime = LocalDateTime.now()
) {
    // Required no-args constructor for JPA
    protected constructor() : this(0, "", LocalDate.now(), LocalDateTime.now())
}
