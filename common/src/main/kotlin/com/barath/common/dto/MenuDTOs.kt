package com.barath.common.dto

import kotlinx.serialization.Serializable

@Serializable
data class MenuRequest(
    val userId: String,
    val date: String, // YYYY-MM-DD
    val mealType: MealType,
    val items: List<String>,
    val specialItems: List<String> = emptyList()
)

@Serializable
data class MenuResponse(
    val id: String,
    val date: String,
    val mealType: MealType,
    val items: List<String>,
    val specialItems: List<String>
)

@Serializable
enum class MealType {
    BREAKFAST,
    LUNCH,
    DINNER
}
