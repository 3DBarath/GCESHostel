package com.barath.common.data

import kotlinx.serialization.Serializable

@Serializable
data class Menu(
    val mealTime: String,
    val monday: String,
    val tuesday: String,
    val wednesday: String,
    val thursday: String,
    val friday: String,
    val saturday: String,
    val sunday: String
)