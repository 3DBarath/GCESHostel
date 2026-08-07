package com.barath.common.dto

import kotlinx.serialization.Serializable

@Serializable
data class TokenItemDTO(
    val id: Long,
    val name: String,
    val mealType: String,
    val day: String = "",
    val isHalted: Boolean = false,
    val isLocked: Boolean = false,
    val closingDay: String? = null,
    val closingTime: String? = null
)

@Serializable
data class AvailableTokensResponse(
    val date: String,
    val tokens: List<TokenItemDTO>
)

@Serializable
data class TokenStatsItem(
    val tokenName: String,
    val totalCount: Long,
    val maleCount: Long,
    val femaleCount: Long,
    val yearBreakdown: Map<Int, Long>,
    val classBreakdown: Map<String, Long>
)

@Serializable
data class TokenStatsResponse(
    val date: String,
    val dayName: String,
    val stats: List<TokenStatsItem>
)

@Serializable
data class UpdateTokenClosingRequest(
    val closingDay: String? = null,
    val closingTime: String? = null
)
