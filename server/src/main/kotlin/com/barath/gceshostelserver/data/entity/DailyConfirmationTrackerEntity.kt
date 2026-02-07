package com.barath.gceshostelserver.data.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.time.LocalDate
import java.util.*

@Entity
@Table(name = "daily_confirmation_tracker")
data class DailyConfirmationTrackerEntity(
    @Id
    val id: String = UUID.randomUUID().toString(),

    @Column(name = "user_id", nullable = false)
    val userId: String,

    @Column(name = "confirmation_date", nullable = false)
    val confirmationDate: LocalDate,

    @Column(name = "confirmation_count", nullable = false)
    var confirmationCount: Int = 0,

    @Column(name = "last_confirmed_at")
    var lastConfirmedAt: Instant? = null
)
