package com.barath.gceshostel.domain.usecase.developer

import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Named
import kotlin.system.measureTimeMillis

sealed class ServerHealthStatus {
    object Checking : ServerHealthStatus()
    data class Up(val latencyMs: Long) : ServerHealthStatus()
    object Down : ServerHealthStatus()
}

class ServerHealthCheckUseCase @Inject constructor(
    @Named("Bare") private val client: OkHttpClient
) {
    suspend fun checkServer(baseUrl: String): ServerHealthStatus {
        val url = if (baseUrl.endsWith("/")) "${baseUrl}api/debug/alive" else "$baseUrl/api/debug/alive"
        val request = Request.Builder()
            .url(url)
            .get()
            .build()

        var latency: Long = -1
        return try {
            latency = measureTimeMillis {
                val response = client.newCall(request).execute()
                val body = response.body?.string()
                val isUp = response.isSuccessful && body?.contains("SERVER ALIVE") == true
                response.close()
                if (!isUp) return ServerHealthStatus.Down
            }
            ServerHealthStatus.Up(latency)
        } catch (e: Exception) {
            ServerHealthStatus.Down
        }
    }
}
