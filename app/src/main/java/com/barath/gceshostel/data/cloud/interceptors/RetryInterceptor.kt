package com.barath.gceshostel.data.cloud.interceptors

import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
import javax.inject.Inject

class RetryInterceptor @Inject constructor() : Interceptor {

    private val maxRetries = 3
    private val initialDelay = 500L
    private val maxDelay = 3000L
    private val factor = 2.0

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        
        // Only retry idempotent methods or read operations to be safe
        // POST is not typically safe to retry automatically unless we know it's idempotent
        // But for mobile resilience, often we retry anyway on network errors (not server errors)
        
        var currentRetry = 0
        var response: Response? = null
        var exception: Exception? = null

        while (currentRetry < maxRetries) {
            try {
                response = chain.proceed(request)
                
                // If success or client error (4xx), do not retry
                // Only retry on server error (5xx)
                if (response.isSuccessful || response.code in 400..499) {
                    return response
                }
                
                // If 5xx, consume body and retry
                response.close()
                
            } catch (e: IOException) {
                exception = e
            }

            currentRetry++
            if (currentRetry < maxRetries) {
                val delay = (initialDelay * Math.pow(factor, (currentRetry - 1).toDouble())).toLong()
                    .coerceAtMost(maxDelay)
                try {
                    Thread.sleep(delay)
                } catch (e: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            }
        }

        // Return the last response if available, or throw the last exception
        if (response != null) {
            return response
        }
        
        throw exception ?: IOException("Request failed after $maxRetries retries")
    }
}
