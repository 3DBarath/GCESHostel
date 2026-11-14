package com.barath.gceshostel.data.cloud

import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject

class RateLimitHeaderInterceptor @Inject constructor(
    private val rateLimitManager: RateLimitManager
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())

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
            rateLimitManager.updateFromHeaders(null)
        } else if (response.isSuccessful) {
            rateLimitManager.clearBan()
            rateLimitManager.updateFromHeaders(null)
        } else {
            val remainingHeader = response.header("X-Rate-Limit-Remaining")
            if (remainingHeader != null) {
                try {
                    val remaining = remainingHeader.toInt()
                    rateLimitManager.updateFromHeaders(remaining)
                } catch (_: NumberFormatException) {
                }
            }
        }

        return response
    }
}
