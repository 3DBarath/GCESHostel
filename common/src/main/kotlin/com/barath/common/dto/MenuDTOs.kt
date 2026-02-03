package com.barath.common.dto

import kotlinx.serialization.Serializable

@Serializable
data class WeeklyMenuUpdateRequest(
    val userId: String,
    val updates: List<WeeklyMenuDto>
)

@Serializable
data class WeeklyMenuDto(
    val mealType: String, // BREAKFAST, LUNCH, DINNER
    val mon: String,
    val tue: String,
    val wed: String,
    val thu: String,
    val fri: String,
    val sat: String,
    val sun: String,
    val tokens: List<TokenItemDTO> = emptyList() // Tokens associated with this meal row
)

@Serializable
data class MenuResponse(
    val id: String = "", // Deprecated/Placeholder
    val date: String,
    val mealTime: MealTime,
    val items: List<String>,
    val specialItems: List<String> = emptyList()
)

@Serializable
enum class MealTime {
    BREAKFAST,
    LUNCH,
    DINNER
}

