package com.barath.gceshostelserver.monitoring

import org.aspectj.lang.ProceedingJoinPoint
import org.aspectj.lang.annotation.Around
import org.aspectj.lang.annotation.Aspect
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * AOP aspect that intercepts all [Timed] methods and collects:
 * - invocation count
 * - total elapsed time (nanoseconds)
 * - max elapsed time (nanoseconds)
 * - error count
 *
 * Exposes a snapshot for the [MonitoringController] and logs any call
 * that exceeds the SLOW_THRESHOLD_MS.
 */
@Aspect
@Component
class PerformanceMonitorAspect {

    private val logger = LoggerFactory.getLogger(PerformanceMonitorAspect::class.java)

    data class EndpointMetric(
        val invocationCount: AtomicLong = AtomicLong(0),
        val totalTimeNanos: AtomicLong = AtomicLong(0),
        val maxTimeNanos: AtomicLong = AtomicLong(0),
        val errorCount: AtomicLong = AtomicLong(0)
    )

    /** Key = className.methodName — one metric bucket per unique endpoint */
    private val metrics = ConcurrentHashMap<String, EndpointMetric>()

    /** Calls slower than this threshold are logged as warnings */
    private val SLOW_THRESHOLD_MS = 200L

    @Around("@annotation(com.barath.gceshostelserver.monitoring.Timed) || @within(com.barath.gceshostelserver.monitoring.Timed)")
    fun measure(joinPoint: ProceedingJoinPoint): Any? {
        val key = buildKey(joinPoint)
        val metric = metrics.computeIfAbsent(key) { EndpointMetric() }
        val start = System.nanoTime()

        return try {
            val result = joinPoint.proceed()
            recordSuccess(metric, start)
            result
        } catch (e: Throwable) {
            metric.errorCount.incrementAndGet()
            recordSuccess(metric, start) // still track time even on error
            throw e
        }
    }

    // ---------- public accessors for MonitoringController ----------

    /** Return a consistent snapshot of all metrics at this instant. */
    fun getMetricsSnapshot(): Map<String, MetricSnapshot> {
        return metrics.mapValues { (_, m) ->
            val count = m.invocationCount.get()
            MetricSnapshot(
                invocationCount = count,
                totalTimeMillis = nanosToMillis(m.totalTimeNanos.get()),
                avgTimeMillis = if (count > 0) nanosToMillis(m.totalTimeNanos.get()) / count else 0.0,
                maxTimeMillis = nanosToMillis(m.maxTimeNanos.get()),
                errorCount = m.errorCount.get()
            )
        }
    }

    /** Reset all collected metrics (e.g. on admin request or periodic flush). */
    fun resetMetrics() {
        metrics.clear()
    }

    data class MetricSnapshot(
        val invocationCount: Long,
        val totalTimeMillis: Double,
        val avgTimeMillis: Double,
        val maxTimeMillis: Double,
        val errorCount: Long
    )

    // ---------- private helpers ----------

    private fun buildKey(joinPoint: ProceedingJoinPoint): String {
        val className = joinPoint.target::class.simpleName ?: joinPoint.target.javaClass.simpleName
        return "${className}.${joinPoint.signature.name}"
    }

    private fun recordSuccess(metric: EndpointMetric, startNanos: Long) {
        val elapsed = System.nanoTime() - startNanos
        metric.invocationCount.incrementAndGet()
        metric.totalTimeNanos.addAndGet(elapsed)

        // compare-and-set loop for max
        while (true) {
            val currentMax = metric.maxTimeNanos.get()
            if (elapsed <= currentMax) break
            if (metric.maxTimeNanos.compareAndSet(currentMax, elapsed)) break
        }

        val millis = elapsed / 1_000_000
        if (millis > SLOW_THRESHOLD_MS) {
            logger.warn("SLOW [${buildKeyForLog()}] ${millis}ms")
        }
    }

    private fun buildKeyForLog(): String = ""

    private fun nanosToMillis(nanos: Long): Double = nanos / 1_000_000.0
}
