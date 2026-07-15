package com.barath.gceshostelserver.sse

import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

@Component
class SseEmitterManager {

    private val logger = LoggerFactory.getLogger(SseEmitterManager::class.java)

    /** userId → list of active emitters (a user may have multiple tabs/devices) */
    private val userEmitters = ConcurrentHashMap<String, CopyOnWriteArrayList<SseEmitter>>()

    /** All emitters (for broadcasts not targeted at a specific user) */
    private val allEmitters = CopyOnWriteArrayList<SseEmitter>()

    companion object {
        private const val DEFAULT_TIMEOUT: Long = 30 * 60 * 1000L // 30 minutes
    }

    /**
     * Create a new SSE subscription for a user.
     */
    fun subscribe(userId: String, timeout: Long = DEFAULT_TIMEOUT): SseEmitter {
        val emitter = SseEmitter(timeout)

        // Register with user-specific list
        val userList = userEmitters.computeIfAbsent(userId) { CopyOnWriteArrayList() }
        userList.add(emitter)
        allEmitters.add(emitter)

        // Send an initial heartbeat to confirm connection
        try {
            emitter.send(
                SseEmitter.event()
                    .name("connected")
                    .data("""{"userId":"$userId","timestamp":"${System.currentTimeMillis()}"}""")
            )
        } catch (e: IOException) {
            logger.warn("Failed to send initial SSE event to user $userId: ${e.message}")
        }

        // Cleanup on completion/timeout/error
        emitter.onCompletion {
            removeEmitter(userId, emitter)
        }
        emitter.onTimeout {
            logger.debug("SSE timeout for user $userId")
            removeEmitter(userId, emitter)
        }
        emitter.onError { e ->
            logger.debug("SSE error for user $userId: ${e.message}")
            removeEmitter(userId, emitter)
        }

        logger.debug("SSE subscribed: user=$userId, active=${allEmitters.size}")
        return emitter
    }

    /**
     * Send an event to a specific user.
     */
    fun sendToUser(userId: String, eventName: String, data: String) {
        val emitters = userEmitters[userId] ?: return
        val iterator = emitters.iterator()
        while (iterator.hasNext()) {
            val emitter = iterator.next()
            try {
                emitter.send(
                    SseEmitter.event()
                        .name(eventName)
                        .data(data)
                )
            } catch (e: IOException) {
                logger.debug("Removing stale SSE emitter for user $userId")
                removeEmitter(userId, emitter)
            }
        }
    }

    /**
     * Broadcast an event to all connected clients.
     */
    fun broadcast(eventName: String, data: String) {
        val iterator = allEmitters.iterator()
        while (iterator.hasNext()) {
            val emitter = iterator.next()
            try {
                emitter.send(
                    SseEmitter.event()
                        .name(eventName)
                        .data(data)
                )
            } catch (e: IOException) {
                // Find and remove the stale emitter from user mappings too
                removeStaleEmitter(emitter)
            }
        }
    }

    /**
     * Get count of active connections.
     */
    fun activeConnectionCount(): Int = allEmitters.size

    private fun removeEmitter(userId: String, emitter: SseEmitter) {
        userEmitters[userId]?.remove(emitter)
        if (userEmitters[userId]?.isEmpty() == true) {
            userEmitters.remove(userId)
        }
        allEmitters.remove(emitter)
    }

    private fun removeStaleEmitter(emitter: SseEmitter) {
        allEmitters.remove(emitter)
        userEmitters.values.forEach { list -> list.remove(emitter) }
        userEmitters.entries.removeIf { it.value.isEmpty() }
    }
}
