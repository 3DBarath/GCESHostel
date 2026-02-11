package com.barath.gceshostel.data.cloud

import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject

/**
 * Client-side interceptor that captures rate limit headers from ALL responses.
 * Updates the RateLimitManager so the UI can show remaining requests.
 */
class RateLimitHeaderInterceptor @Inject constructor(
    private val rateLimitManager: RateLimitManager
) : Interceptor {
    
    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        
        // Extract X-Rate-Limit-Remaining header (sent by backend on successful requests)
        val remainingHeader = response.header("X-Rate-Limit-Remaining")
        if (remainingHeader != null) {
            try {
                val remaining = remainingHeader.toInt()
                rateLimitManager.updateFromHeaders(remaining)
            } catch (e: NumberFormatException) {
                // Ignore invalid header
            }
        }
        
        // Extract Retry-After header (sent on 429 responses)
        if (response.code == 429) {
            val retryAfterHeader = response.header("Retry-After") 
                ?: response.header("X-Rate-Limit-Retry-After-Seconds")
            
            if (retryAfterHeader != null) {
                try {
                    val retryAfter = retryAfterHeader.toLong()
                    rateLimitManager.updateBanStatus(retryAfter)
                } catch (e: NumberFormatException) {
                    rateLimitManager.updateBanStatus(null)
                }
            }
        } else if (response.isSuccessful) {
            // Clear ban status on successful request
            rateLimitManager.clearBan()
        }
        
        return response
    }
}
