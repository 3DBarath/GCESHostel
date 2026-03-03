package com.barath.common.dto

import kotlinx.serialization.Serializable

@Serializable
data class DailyMessStatsDto(
    val total_bf: Long,
    val total_ln: Long,
    val total_dn: Long,
    val male_bf: Long = 0,
    val female_bf: Long = 0,
    val male_ln: Long = 0,
    val female_ln: Long = 0,
    val male_dn: Long = 0,
    val female_dn: Long = 0,


    val male_bf_verified: Long = 0,
    val male_bf_auto: Long = 0,
    val female_bf_verified: Long = 0,
    val female_bf_auto: Long = 0,

    val male_ln_verified: Long = 0,
    val male_ln_auto: Long = 0,
    val female_ln_verified: Long = 0,
    val female_ln_auto: Long = 0,

    val male_dn_verified: Long = 0,
    val male_dn_auto: Long = 0,
    val female_dn_verified: Long = 0,
    val female_dn_auto: Long = 0,

    val total_unverified: Long = 0,

    val plan_label: String = "",
    val plan_date: String = ""
)
