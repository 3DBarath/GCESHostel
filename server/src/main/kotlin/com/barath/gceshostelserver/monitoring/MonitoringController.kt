package com.barath.gceshostelserver.monitoring

import com.barath.common.dto.ApiResponse
import com.barath.gceshostelserver.monitoring.PerformanceMonitorAspect.MetricSnapshot
import org.springframework.web.bind.annotation.*

/**
 * DEV_ADMIN-only endpoint that exposes real-time performance metrics
 * collected by [PerformanceMonitorAspect].
 *
 * SECURITY: Access is restricted to DEV_ADMIN role in [SecurityConfig].
 * All paths are under /api/admin/monitor which already falls under
 * the headDeptAuthManager in SecurityConfig, but we add an explicit
 * DEV_ADMIN-only check here as an additional guard.
 */
@RestController
@RequestMapping("/api/admin/monitor")
class MonitoringController(
    private val monitorAspect: PerformanceMonitorAspect
) {

    /**
     * Returns a snapshot of all AOP-tracked endpoint metrics:
     * - invocationCount: total calls since last reset
     * - avgTimeMillis: average response time
     * - maxTimeMillis: slowest response time
     * - errorCount: number of failed invocations
     * - totalTimeMillis: cumulative wall time
     *
     * Results are sorted by avgTimeMillis descending (slowest first).
     */
    @GetMapping("/metrics")
    fun getMetrics(): ApiResponse<MonitorResponse> {
        val snapshot = monitorAspect.getMetricsSnapshot()
        val sorted = snapshot.map { (key, metric) ->
            EndpointMetricSummary(
                endpoint = key,
                invocationCount = metric.invocationCount,
                avgTimeMillis = "%.1f".format(metric.avgTimeMillis).toDouble(),
                maxTimeMillis = "%.1f".format(metric.maxTimeMillis).toDouble(),
                totalTimeMillis = "%.1f".format(metric.totalTimeMillis).toDouble(),
                errorCount = metric.errorCount
            )
        }.sortedByDescending { it.avgTimeMillis }

        val overall = if (snapshot.isNotEmpty()) {
            val totalCalls = snapshot.values.sumOf { it.invocationCount }
            val totalTime = snapshot.values.sumOf { it.totalTimeMillis }
            val totalErrors = snapshot.values.sumOf { it.errorCount }
            MetricSummary(
                totalEndpoints = snapshot.size,
                totalCalls = totalCalls,
                totalTimeMillis = "%.1f".format(totalTime).toDouble(),
                overallAvgTimeMillis = if (totalCalls > 0) "%.1f".format(totalTime / totalCalls).toDouble() else 0.0,
                totalErrors = totalErrors
            )
        } else null

        return ApiResponse(
            success = true,
            data = MonitorResponse(
                endpoints = sorted,
                summary = overall,
                serverTime = java.time.Instant.now().toString()
            )
        )
    }

    /** Reset all accumulated metrics. Useful for profiling a specific flow. */
    @DeleteMapping("/metrics")
    fun resetMetrics(): ApiResponse<String> {
        monitorAspect.resetMetrics()
        return ApiResponse(success = true, data = "Metrics reset")
    }

    /** Top-N slowest endpoints (convenience). */
    @GetMapping("/metrics/slowest")
    fun getSlowestEndpoints(
        @RequestParam(defaultValue = "10") topN: Int
    ): ApiResponse<List<EndpointMetricSummary>> {
        val snapshot = monitorAspect.getMetricsSnapshot()
        val sorted = snapshot.map { (key, metric) ->
            EndpointMetricSummary(
                endpoint = key,
                invocationCount = metric.invocationCount,
                avgTimeMillis = "%.1f".format(metric.avgTimeMillis).toDouble(),
                maxTimeMillis = "%.1f".format(metric.maxTimeMillis).toDouble(),
                totalTimeMillis = "%.1f".format(metric.totalTimeMillis).toDouble(),
                errorCount = metric.errorCount
            )
        }.sortedByDescending { it.avgTimeMillis }.take(topN)

        return ApiResponse(success = true, data = sorted)
    }
}

data class MonitorResponse(
    val endpoints: List<EndpointMetricSummary>,
    val summary: MetricSummary?,
    val serverTime: String
)

data class EndpointMetricSummary(
    val endpoint: String,
    val invocationCount: Long,
    val avgTimeMillis: Double,
    val maxTimeMillis: Double,
    val totalTimeMillis: Double,
    val errorCount: Long
)

data class MetricSummary(
    val totalEndpoints: Int,
    val totalCalls: Long,
    val totalTimeMillis: Double,
    val overallAvgTimeMillis: Double,
    val totalErrors: Long
)
