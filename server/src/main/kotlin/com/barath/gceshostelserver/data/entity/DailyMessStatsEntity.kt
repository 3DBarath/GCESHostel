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

    // BREAKFAST
    val male_bf_verified: Int = 0,
    val male_bf_auto: Int = 0,
    val male_bf_total: Int = 0,

    val female_bf_verified: Int = 0,
    val female_bf_auto: Int = 0,
    val female_bf_total: Int = 0,

    // LUNCH
    val male_ln_verified: Int = 0,
    val male_ln_auto: Int = 0,
    val male_ln_total: Int = 0,

    val female_ln_verified: Int = 0,
    val female_ln_auto: Int = 0,
    val female_ln_total: Int = 0,

    // DINNER
    val male_dn_verified: Int = 0,
    val male_dn_auto: Int = 0,
    val male_dn_total: Int = 0,

    val female_dn_verified: Int = 0,
    val female_dn_auto: Int = 0,
    val female_dn_total: Int = 0,

    val total_unverified_students: Int = 0
)
