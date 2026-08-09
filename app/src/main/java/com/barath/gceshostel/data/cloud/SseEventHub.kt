package com.barath.gceshostel.data.cloud

import com.barath.gceshostel.data.local.SessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * App-wide hub for server-sent events.
 *
 * Maintains a single SSE connection (via [SseConnectionManager]) and fans
 * events out to every subscriber. The connection starts on the first
 * subscriber and is cancelled when the last subscriber disappears.
 *
 * Subscribers filter by event name, e.g. `sseEventHub.events("token_version")`.
 */
@Singleton
class SseEventHub @Inject constructor(
    private val sseConnectionManager: SseConnectionManager,
    private val sessionManager: SessionManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _events = MutableSharedFlow<SseEvent>(extraBufferCapacity = 32)

    /** All SSE events flowing through the hub. */
    val events: SharedFlow<SseEvent> = _events.asSharedFlow()

    private val lock = Any()
    private var subscriberCount = 0
    private var connectionJob: Job? = null

    /** Events of a specific type, starting the shared connection on subscribe. */
    fun events(name: String): Flow<SseEvent> = _events
        .onSubscription { onSubscribed() }
        .onCompletion { onCompleted() }
        .filter { it.name == name }

    private fun onSubscribed() {
        synchronized(lock) {
            subscriberCount++
            if (subscriberCount == 1) start()
        }
    }

    private fun onCompleted() {
        synchronized(lock) {
            subscriberCount--
            if (subscriberCount <= 0) {
                subscriberCount = 0
                stop()
            }
        }
    }

    private fun start() {
        if (connectionJob?.isActive == true) return
        val token = sessionManager.getTokenSync() ?: return
        connectionJob = scope.launch {
            sseConnectionManager.connect(token).collect { event ->
                _events.emit(event)
            }
        }
    }

    private fun stop() {
        connectionJob?.cancel()
        connectionJob = null
        sseConnectionManager.disconnect()
    }
}
