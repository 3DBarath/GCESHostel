package com.barath.gceshostel.data.cloud

import android.util.Log
import com.barath.gceshostel.data.local.SessionManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.retryWhen
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.min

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
    private val serverRegistry: ServerRegistry,
    private val sessionManager: SessionManager,
    private val tokenAuthenticator: TokenAuthenticator
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val client = OkHttpClient.Builder()
        .authenticator(tokenAuthenticator)
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS) // No read timeout for long-lived SSE
        .writeTimeout(0, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    @Volatile
    private var currentEventSource: EventSource? = null

    /**
     * Connect to SSE stream. Emits [SseEvent] objects.
     * The flow is cold — it connects when collected and disconnects when cancelled.
     * Reads the latest token and active server URL on every connection/retry attempt.
     */
    fun connect(): Flow<SseEvent> = callbackFlow {
        val token = sessionManager.getTokenSync()
        if (token.isNullOrBlank()) {
            channel.close(IllegalStateException("No auth token available for SSE"))
            awaitClose { }
            return@callbackFlow
        }
        val baseUrl = serverRegistry.getActiveUrl().trimEnd('/')
        val url = "$baseUrl/api/sse/subscribe"
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Accept", "text/event-stream")
            .build()
        val listener = object : EventSourceListener() {
            override fun onOpen(eventSource: EventSource, response: Response) {}
            override fun onEvent(eventSource: EventSource, id: String?, type: String?, data: String) {
                if (type != null && data.isNotBlank()) trySend(SseEvent(name = type, data = data))
            }
            override fun onClosed(eventSource: EventSource) {
                channel.close(IOException("SSE stream closed by server"))
            }
            override fun onFailure(eventSource: EventSource, t: Throwable?, response: Response?) {
                val error = t ?: IOException("SSE connection failed with HTTP ${response?.code ?: "unknown"}")
                channel.close(error)
            }
        }
        val factory = EventSources.createFactory(client)
        currentEventSource = factory.newEventSource(request, listener)
        awaitClose { currentEventSource?.cancel(); currentEventSource = null }
    }.retryWhen { cause, attempt ->
        if (sessionManager.getTokenSync().isNullOrBlank()) {
            Log.i("SseClient", "Stopping SSE reconnect: no active auth token")
            false
        } else {
            Log.w("SseClient", "SSE connection lost (attempt ${attempt + 1}): ${cause.message}")
            kotlinx.coroutines.delay((1L shl min(attempt.toInt(), 5)) * 1000L)
            true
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
