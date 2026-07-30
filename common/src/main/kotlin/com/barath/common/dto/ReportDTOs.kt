package com.barath.common.dto

import kotlinx.serialization.Serializable

@Serializable
data class MonthlyTokenReportRequest(
    val year: Int,
    val month: Int
)

@Serializable
data class MonthlyTokenReportRow(
    val registerNo: String,
    val studentName: String,
    val tokenCounts: Map<String, Long>  // tokenName -> count
)
