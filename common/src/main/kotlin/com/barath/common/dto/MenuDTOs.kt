package com.barath.common.dto

import kotlinx.serialization.Serializable

@Serializable
data class WeeklyMenuUpdateRequest(
    val userId: String,
    val updates: List<WeeklyMenuDto>
)

@Serializable
data class WeeklyMenuDto(
    val mealType: String,
    val mon: String,
    val tue: String,
    val wed: String,
    val thu: String,
    val fri: String,
    val sat: String,
    val sun: String,
    val tokens: List<TokenItemDTO> = emptyList()
)

@Serializable
data class MenuResponse(
    val id: String = "",
    val date: String,
    val mealTime: MealTime,
    val items: List<String>,
    val specialItems: List<String> = emptyList()
)

@Serializable
enum class MealTime {
    BREAKFAST,
    LUNCH,
    SNACKS,
    DINNER
}

