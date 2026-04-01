package com.barath.gceshostel.domain.usecase.developer

import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Named

sealed class ServerHealthStatus {
    object Checking : ServerHealthStatus()
    object Up : ServerHealthStatus()
    object Down : ServerHealthStatus()
}

class ServerHealthCheckUseCase @Inject constructor(
    @Named("Bare") private val client: OkHttpClient
) {
    suspend fun checkServer(baseUrl: String): Boolean {
        val url = if (baseUrl.endsWith("/")) "${baseUrl}api/debug/alive" else "$baseUrl/api/debug/alive"
        val request = Request.Builder()
            .url(url)
            .get()
            .build()

        return try {
            val response = client.newCall(request).execute()
            val isUp = response.isSuccessful && response.body?.string()?.contains("SERVER ALIVE") == true
            response.close()
            isUp
        } catch (e: Exception) {
            false
        }
    }
}
