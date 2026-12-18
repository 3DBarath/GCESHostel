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

/** One token type a student took in a month. */
@Serializable
data class TokenMonthCount(val name: String, val count: Int)

/** A student's tokens in one month ("yyyy-MM"), split by token type. */
@Serializable
data class TokenHistoryMonth(val month: String, val total: Int, val tokens: List<TokenMonthCount>)

/**
 * Whether the student is away on an approved mess reduction today: from the
 * leaving day until the day before [backOn], attendance, tokens and meals are closed.
 */
@Serializable
data class MessReductionLock(
    val locked: Boolean,
    val leaveDate: String? = null,
    val backOn: String? = null,
    val message: String? = null
)
