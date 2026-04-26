package com.barath.common.dto

import kotlinx.serialization.Serializable

@Serializable
data class WeeklyDietPlanRequest(
    val userId: String,
    val mon_bf: Boolean, val mon_ln: Boolean, val mon_dn: Boolean,
    val tue_bf: Boolean, val tue_ln: Boolean, val tue_dn: Boolean,
    val wed_bf: Boolean, val wed_ln: Boolean, val wed_dn: Boolean,
    val thu_bf: Boolean, val thu_ln: Boolean, val thu_dn: Boolean,
    val fri_bf: Boolean, val fri_ln: Boolean, val fri_dn: Boolean,
    val sat_bf: Boolean, val sat_ln: Boolean, val sat_dn: Boolean,
    val sun_bf: Boolean, val sun_ln: Boolean, val sun_dn: Boolean
)

@Serializable
data class DailyStatusRequest(
    val userId: String,
    val next_day_bf: Boolean,
    val next_day_ln: Boolean,
    val next_day_dn: Boolean
)

@Serializable
data class DailyStatusResponse(
    val next_day_bf: Boolean,
    val next_day_ln: Boolean,
    val next_day_dn: Boolean,
    val confirmationCount: Int = 0,
    val hasConfirmedToday: Boolean = false,
    val isVerified: Boolean = false,
    val plan_label: String? = null,
    val plan_date: String? = null
)
