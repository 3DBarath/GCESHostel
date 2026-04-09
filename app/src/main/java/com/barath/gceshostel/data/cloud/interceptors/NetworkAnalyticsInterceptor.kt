package com.barath.gceshostel.data.cloud.interceptors

import android.util.Log
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject

class NetworkAnalyticsInterceptor @Inject constructor() : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val startNs = System.nanoTime()

        try {
            val response = chain.proceed(request)
            val tookMs = (System.nanoTime() - startNs) / 1e6

            val peekBody = response.peekBody(1024 * 1024)
            val size = peekBody.contentLength()
            val sizeStr = if (size >= 0) "$size bytes" else "unknown"

            Log.d(
                "NetworkAnalytics",
                String.format(
                    "Method: %s | URL: %s | Status: %s | Time: %.1fms | Size: %s",
                    request.method,
                    request.url,
                    response.code,
                    tookMs,
                    sizeStr
                )
            )







            return response
        } catch (e: Exception) {
            val tookMs = (System.nanoTime() - startNs) / 1e6
            Log.e(
                "NET_METRICS",
                String.format(
                    "Method: %s | URL: %s | FAILED | Time: %.1fms | Error: %s",
                    request.method,
                    request.url,
                    tookMs,
                    e.message
                )
            )
            throw e
        }
    }
}
