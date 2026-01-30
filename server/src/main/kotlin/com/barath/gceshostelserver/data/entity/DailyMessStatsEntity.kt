package com.barath.gceshostelserver.data.entity

import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.LocalDate

@Entity
@Table(name = "daily_mess_stats")
class DailyMessStatsEntity(
    @Id
    val date: LocalDate,

    val total_bf: Int = 0,
    val total_ln: Int = 0,
    val total_dn: Int = 0
)
