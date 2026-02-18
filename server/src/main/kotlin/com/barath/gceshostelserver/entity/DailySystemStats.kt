package com.barath.gceshostelserver.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.LocalDate

@Entity
@Table(name = "daily_system_stats")
data class DailySystemStats(
    @Id
    @Column(name = "date")
    val date: LocalDate = LocalDate.now(),

    @Column(name = "email_count")
    var emailCount: Int = 0
)
