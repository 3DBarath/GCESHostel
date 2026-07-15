package com.barath.gceshostelserver.monitoring

/**
 * Annotation to mark controller endpoints for performance monitoring.
 *
 * Apply to any controller method (or the whole class) to automatically track:
 * - invocation count
 * - total and max execution time
 * - error count
 *
 * Tracked metrics are exposed via [PerformanceMonitorAspect] and consumed
 * by [MonitoringController] for the DEV_ADMIN dashboard.
 */
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
annotation class Timed
