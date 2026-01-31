package com.barath.common.dto

import kotlinx.serialization.Serializable

@Serializable
data class TokenItemDTO(
    val id: Long,
    val name: String,
    val mealType: String,
    val day: String = "" // Added for Weekly View
)

@Serializable
data class AvailableTokensResponse(
    val date: String,
    val tokens: List<TokenItemDTO>
)
