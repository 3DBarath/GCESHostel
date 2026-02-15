package com.barath.gceshostel.data.cloud.interceptors

import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CircuitBreakerInterceptor @Inject constructor() : Interceptor {

    private val failureThreshold = 5
    private val cooldownMillis = 30_000L // 30 seconds

    // Host -> FailureCount
    private val failureCounts = ConcurrentHashMap<String, Int>()

    // Host -> LastFailureTimestamp
    private val lastFailureTimes = ConcurrentHashMap<String, Long>()

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val host = request.url.host

        if (isOpen(host)) {
            // User-friendly message instead of "Circuit Breaker OPEN"
            throw IOException("Service is currently unavailable, please try again later.")
        }

        try {
            val response = chain.proceed(request)

            if (response.isSuccessful) {
                reset(host)
            } else if (response.code >= 500) {
                recordFailure(host)
            }
            // 4xx are not considered system failures for circuit breaking

            return response
        } catch (e: Exception) {
            recordFailure(host)
            throw e
        }
    }

    private fun isOpen(host: String): Boolean {
        val lastFailureToken = lastFailureTimes[host]
        val failures = failureCounts[host] ?: 0

        if (failures >= failureThreshold) {
            val now = System.currentTimeMillis()
            return if (now - (lastFailureToken ?: 0L) < cooldownMillis) {
                true // Still cooling down
            } else {
                // Half-open: Allow one request to pass through
                // We typically just let it pass, if it fails it resets timer
                false
            }
        }
        return false
    }

    private fun recordFailure(host: String) {
        val current = failureCounts[host] ?: 0
        failureCounts[host] = current + 1
        lastFailureTimes[host] = System.currentTimeMillis()
    }

    private fun reset(host: String) {
        failureCounts.remove(host)
        lastFailureTimes.remove(host)
    }
}
