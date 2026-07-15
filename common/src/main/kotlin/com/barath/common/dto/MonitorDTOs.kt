package com.barath.common.dto

import kotlinx.serialization.Serializable

@Serializable
data class MonitorResponse(
    val endpoints: List<EndpointMetricSummary> = emptyList(),
    val summary: MetricSummary? = null,
    val serverTime: String = ""
)

@Serializable
data class EndpointMetricSummary(
    val endpoint: String,
    val invocationCount: Long,
    val avgTimeMillis: Double,
    val maxTimeMillis: Double,
    val totalTimeMillis: Double,
    val errorCount: Long
)

@Serializable
data class MetricSummary(
    val totalEndpoints: Int,
    val totalCalls: Long,
    val totalTimeMillis: Double,
    val overallAvgTimeMillis: Double,
    val totalErrors: Long
)

@Serializable
data class SseConnectionInfo(
    val activeConnections: Int = 0,
    val users: List<String> = emptyList()
)
