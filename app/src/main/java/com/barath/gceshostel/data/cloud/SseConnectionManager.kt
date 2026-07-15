package com.barath.gceshostel.data.cloud

import android.util.Log
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.retryWhen
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.min

/**
 * Manages SSE connection lifecycle with automatic reconnection.
 *
 * Provides a [Flow] of [SseEvent] that automatically retries
 * with exponential backoff on connection failure.
 */
@Singleton
class SseConnectionManager @Inject constructor(
    private val sseClient: SseClient
) {
    private val logger = "SseConnectionManager"

    /**
     * Connect to the SSE stream with auto-reconnect.
     * Each call creates a new connection flow. Dispose via cancellation.
     */
    fun connect(token: String): Flow<SseEvent> {
        return sseClient.connect(token)
            .retryWhen { cause, attempt ->
                Log.w(logger, "SSE connection lost (attempt ${attempt + 1}): ${cause.message}")
                val delayMs = (1L shl min(attempt.toInt(), 5)) * 1000L // 1s, 2s, 4s... max 32s
                kotlinx.coroutines.delay(delayMs)
                true
            }
    }

    /**
     * Disconnect the current SSE connection.
     */
    fun disconnect() {
        sseClient.disconnect()
    }
}
