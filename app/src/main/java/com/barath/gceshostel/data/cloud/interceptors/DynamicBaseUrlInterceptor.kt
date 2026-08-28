package com.barath.gceshostel.data.cloud.interceptors

import android.util.Log
import com.barath.gceshostel.data.cloud.ServerRegistry
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
import java.net.SocketTimeoutException
import javax.inject.Inject

/**
 * A stateless, distributed base URL interceptor.
 *
 * For every request, it gets the ordered snapshot of healthy servers
 * (primary first, followed by fallbacks), and iterates through them
 * only falling back to secondary nodes if the primary fails.
 */
class DynamicBaseUrlInterceptor @Inject constructor(
    private val serverRegistry: ServerRegistry
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        
        // Priority order: primary first, fallback nodes only when earlier nodes fail/quarantined
        val healthyServers = serverRegistry.getAvailableServers()
        var lastException: Exception? = null

        for (baseUrlStr in healthyServers) {
            val baseUrl = baseUrlStr.toHttpUrlOrNull()
            if (baseUrl == null) {
                Log.e("DynamicBaseUrl", "Failed to parse server URL: $baseUrlStr")
                continue
            }

            val newUrl = originalRequest.url.newBuilder()
                .scheme(baseUrl.scheme)
                .host(baseUrl.host)
                .port(baseUrl.port)
                .build()
            
            val request = originalRequest.newBuilder().url(newUrl).build()

            try {
                val response = chain.proceed(request)
                
                // If it's a server failure (5xx, including Cloudflare/proxy errors like 52x/530), report and try next
                if (response.code in 500..599) {
                    Log.w("DynamicBaseUrl", "Node $baseUrlStr returned ${response.code}. Reporting failure and moving to next node.")
                    serverRegistry.reportFailure(baseUrlStr)
                    response.close()
                    continue
                }
                
                // Success (or client error like 401/403) - return immediately
                return response
            } catch (e: Exception) {
                // Cancellation Safety: If the request was explicitly canceled (e.g. Navigating away),
                // do NOT retry on other nodes. This prevents network thrashing.
                if (e is IOException && e.message?.contains("canceled", ignoreCase = true) == true) {
                    throw e
                }

                if (e is IOException || e is SocketTimeoutException || e is java.net.ConnectException) {
                    Log.e("DynamicBaseUrl", "Node $baseUrlStr failed with ${e.javaClass.simpleName}: ${e.message}. Reporting failure.")
                    serverRegistry.reportFailure(baseUrlStr)
                    lastException = e
                    continue
                }
                throw e
            }
        }

        // If we reach here, all healthy nodes failed.
        throw lastException ?: IOException("Connection failed. The server might be waking up. Please try again.")
    }
}
