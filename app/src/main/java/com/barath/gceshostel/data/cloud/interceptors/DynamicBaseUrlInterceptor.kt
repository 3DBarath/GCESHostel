package com.barath.gceshostel.data.cloud.interceptors

import android.util.Log
import com.barath.gceshostel.data.cloud.ServerRegistry
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
import java.net.SocketTimeoutException
import javax.inject.Inject

class DynamicBaseUrlInterceptor @Inject constructor(
    private val serverRegistry: ServerRegistry
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        var request = chain.request()
        var currentServerStr = serverRegistry.getActiveUrl()
        val attemptedUrls = mutableSetOf<String>()

        while (true) {
            attemptedUrls.add(currentServerStr)

            val currentServerHttpUrl = currentServerStr.toHttpUrlOrNull()
            if (currentServerHttpUrl != null) {
                val newUrl = request.url.newBuilder()
                    .scheme(currentServerHttpUrl.scheme)
                    .host(currentServerHttpUrl.host)
                    .port(currentServerHttpUrl.port)
                    .build()
                
                request = request.newBuilder().url(newUrl).build()
            } else {
                Log.e("DynamicBaseUrl", "Failed to parse active server URL: $currentServerStr")
            }

            try {
                val response = chain.proceed(request)
                
                // Server error codes (500-504) or missing endpoints (404)
                if (response.code == 404 || response.code in 500..504) {
                    Log.w("DynamicBaseUrl", "Received ${response.code} from $currentServerStr. Marking as failed.")
                    serverRegistry.reportFailure(currentServerStr)
                    
                    val nextServerStr = serverRegistry.getActiveUrl()
                    if (nextServerStr != currentServerStr && !attemptedUrls.contains(nextServerStr)) {
                        response.close() // Close the failed response before retrying
                        currentServerStr = nextServerStr
                        continue
                    }
                }
                
                return response
            } catch (e: Exception) {
                // Identify actual network connection errors
                if (e is IOException || e is SocketTimeoutException || e is java.net.ConnectException) {
                    Log.e("DynamicBaseUrl", "Network failure (${e.javaClass.simpleName}) on $currentServerStr. Marking as failed.")
                    serverRegistry.reportFailure(currentServerStr)
                    
                    val nextServerStr = serverRegistry.getActiveUrl()
                    if (nextServerStr != currentServerStr && !attemptedUrls.contains(nextServerStr)) {
                        currentServerStr = nextServerStr
                        continue
                    }
                    throw e
                }
                throw e
            }
        }
    }
}
