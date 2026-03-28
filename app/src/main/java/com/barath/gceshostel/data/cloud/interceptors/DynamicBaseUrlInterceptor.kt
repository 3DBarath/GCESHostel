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
        
        // Retrieve dynamic active server URL
        val currentServerStr = serverRegistry.getActiveUrl()
        val currentServerHttpUrl = currentServerStr.toHttpUrlOrNull()
        
        if (currentServerHttpUrl != null) {
            val originalUrl = request.url
            val newUrl = originalUrl.newBuilder()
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
            
            // Server error codes like Bad Gateway (502), Service Unavailable (503), Gateway Timeout (504)
            if (response.code in 502..504) {
                Log.w("DynamicBaseUrl", "Received ${response.code} from $currentServerStr. Marking as failed.")
                serverRegistry.reportFailure(currentServerStr)
            }
            
            return response
        } catch (e: Exception) {
            // Identify actual network connection errors
            if (e is IOException || e is SocketTimeoutException || e is java.net.ConnectException) {
                Log.e("DynamicBaseUrl", "Network failure (${e.javaClass.simpleName}) on $currentServerStr. Marking as failed.")
                serverRegistry.reportFailure(currentServerStr)
            }
            throw e
        }
    }
}
