package com.barath.gceshostel.data.cloud.interceptors

import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
import javax.inject.Inject
import kotlin.math.pow

class RetryInterceptor @Inject constructor() : Interceptor {

    private val maxRetries = 3
    private val initialDelay = 500L
    private val maxDelay = 3000L
    private val factor = 2.0

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()


        var currentRetry = 0
        var response: Response? = null
        var exception: Exception? = null

        while (currentRetry < maxRetries) {
            try {
                response = chain.proceed(request)



                if (response.isSuccessful || response.code in 400..499) {
                    return response
                }


                response.close()

            } catch (e: IOException) {
                // If the request was explicitly canceled, do not retry.
                if (e.message?.contains("canceled", ignoreCase = true) == true) {
                    throw e
                }
                exception = e
            }

            currentRetry++
            if (currentRetry < maxRetries) {
                val delay = (initialDelay * factor.pow((currentRetry - 1).toDouble())).toLong()
                    .coerceAtMost(maxDelay)
                try {
                    Thread.sleep(delay)
                } catch (e: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            }
        }


        if (response != null) {
            return response
        }

        throw exception ?: IOException("Request failed after $maxRetries retries")
    }
}
