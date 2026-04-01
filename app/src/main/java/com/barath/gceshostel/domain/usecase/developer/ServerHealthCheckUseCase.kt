package com.barath.gceshostel.domain.usecase.developer

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Named
import kotlin.system.measureTimeMillis

sealed class ServerHealthStatus {
    object Checking : ServerHealthStatus()
    data class Up(val latencyMs: Long, val version: String? = null) : ServerHealthStatus()
    object Down : ServerHealthStatus()
}

class ServerHealthCheckUseCase @Inject constructor(
    @Named("Bare") private val client: OkHttpClient
) {
    suspend fun checkServer(baseUrl: String): ServerHealthStatus = withContext(Dispatchers.IO) {
        val healthUrl = if (baseUrl.endsWith("/")) "${baseUrl}api/debug/alive" else "$baseUrl/api/debug/alive"
        val versionUrl = if (baseUrl.endsWith("/")) "${baseUrl}api/debug/version" else "$baseUrl/api/debug/version"
        
        val healthRequest = Request.Builder().url(healthUrl).get().build()
        val versionRequest = Request.Builder().url(versionUrl).get().build()

        try {
            var version: String? = null
            val latency = measureTimeMillis {
                val response = client.newCall(healthRequest).execute()
                val body = response.body?.string()
                val isUp = response.isSuccessful && body?.contains("SERVER ALIVE") == true
                response.close()
                if (!isUp) return@withContext ServerHealthStatus.Down
            }

            // If up, try to get version
            try {
                val vResponse = client.newCall(versionRequest).execute()
                if (vResponse.isSuccessful) {
                    val rawBody = vResponse.body?.string() ?: ""
                    // Extract "data":"..." from ApiResponse JSON
                    version = "\"data\"\\s*:\\s*\"(.*?)\"".toRegex()
                        .find(rawBody)?.groupValues?.get(1) ?: rawBody.take(12)
                }
                vResponse.close()
            } catch (e: Exception) {
                // Ignore version fetch failure if health is up
            }

            ServerHealthStatus.Up(latency, version)
        } catch (e: Exception) {
            ServerHealthStatus.Down
        }
    }
}
