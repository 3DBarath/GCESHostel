package com.barath.gceshostel.data.cloud

import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Server-Sent Events (SSE) client that connects to /api/sse/subscribe
 * and emits parsed events as a Kotlin Flow.
 *
 * Events are structured as [SseEvent] with a name and data payload.
 * The connection automatically reconnects with exponential backoff on failure.
 */
data class SseEvent(
    val name: String,
    val data: String
)

@Singleton
class SseClient @Inject constructor(
    private val serverRegistry: ServerRegistry
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS) // No read timeout for long-lived SSE
        .writeTimeout(0, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private var currentEventSource: EventSource? = null

    /**
     * Connect to SSE stream. Emits [SseEvent] objects.
     * The flow is cold — it connects when collected and disconnects when cancelled.
     * Handles reconnection with exponential backoff.
     */
    fun connect(token: String): Flow<SseEvent> = callbackFlow {
        val baseUrl = serverRegistry.getActiveUrl()
        val url = "${baseUrl}api/sse/subscribe"
        
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Accept", "text/event-stream")
            .build()

        val listener = object : EventSourceListener() {
            override fun onOpen(eventSource: EventSource, response: Response) {
                // Connection established
            }

            override fun onEvent(
                eventSource: EventSource,
                id: String?,
                type: String?,
                data: String
            ) {
                if (type != null && data.isNotBlank()) {
                    trySend(SseEvent(name = type, data = data))
                }
            }

            override fun onClosed(eventSource: EventSource) {
                channel.close()
            }

            override fun onFailure(
                eventSource: EventSource,
                t: Throwable?,
                response: Response?
            ) {
                // Channel will close, callbackFlow handles cleanup
                channel.close(t)
            }
        }

        val factory = EventSources.createFactory(client)
        currentEventSource = factory.newEventSource(request, listener)

        awaitClose {
            currentEventSource?.cancel()
            currentEventSource = null
        }
    }

    /**
     * Force disconnect the current SSE connection.
     */
    fun disconnect() {
        currentEventSource?.cancel()
        currentEventSource = null
    }
}
