package com.barath.gceshostelserver.service

import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.getOrThrow
import com.google.firebase.messaging.*
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class FCMService(
    private val userRepository: UserRepository,
    private val firebaseApp: com.google.firebase.FirebaseApp?
) {
    private val logger = LoggerFactory.getLogger(FCMService::class.java)

    /**
     * Updates the FCM token for a user.
     * Uses pessimistic locking to prevent race conditions during concurrent logins.
     */
    @Transactional
    fun updateFcmToken(userId: String, token: String) {
        val user = userRepository.findByIdForUpdate(userId).orElseThrow {
             RuntimeException("User not found: $userId")
        }
        user.fcmToken = token
        userRepository.save(user)
        logger.info("Updated FCM token for user: $userId")
    }

    /**
     * Sends a standard visible notification to a single user.
     * Automatically handles and removes invalid tokens.
     */
    fun sendNotification(targetUserId: String, title: String, body: String) {
        if (!isFirebaseEnabled()) return

        val user = userRepository.getOrThrow(targetUserId, "User")
        val token = user.fcmToken ?: run {
            logger.warn("Skipping notification: No FCM Token for user $targetUserId")
            return
        }

        val message = Message.builder()
            .setToken(token)
            .setNotification(
                Notification.builder()
                    .setTitle(title)
                    .setBody(body)
                    .build()
            )
            // Optional: Add click_action or other data if needed for navigation
            .putData("click_action", "FLUTTER_NOTIFICATION_CLICK")
            .build()

        try {
            val response = FirebaseMessaging.getInstance().send(message)
            logger.info("Sent notification to $targetUserId: $response")
        } catch (e: FirebaseMessagingException) {
            handleFcmException(e, token, targetUserId)
        } catch (e: Exception) {
            logger.error("Unknown error sending notification to $targetUserId", e)
        }
    }

    /**
     * Sends a data-only notification (silent push).
     * Used for background tasks like forced logout or syncing.
     */
    fun sendDataNotification(targetUserId: String, data: Map<String, String>) {
        if (!isFirebaseEnabled()) return

        val user = userRepository.getOrThrow(targetUserId, "User")
        val token = user.fcmToken ?: run {
            logger.warn("Skipping data notification: No FCM Token for user $targetUserId")
            return
        }

        val message = Message.builder()
            .setToken(token)
            .putAllData(data)
            .setAndroidConfig(
                AndroidConfig.builder()
                    .setPriority(AndroidConfig.Priority.HIGH) // High priority ensures delivery in Doze mode
                    .build()
            )
            .build()

        try {
            val response = FirebaseMessaging.getInstance().send(message)
            logger.info("Sent data notification to $targetUserId: $response")
        } catch (e: FirebaseMessagingException) {
            handleFcmException(e, token, targetUserId)
        } catch (e: Exception) {
            logger.error("Unknown error sending data notification to $targetUserId", e)
        }
    }

    /**
     * Sends a notification to a Topic (e.g. "all_students", "menu_updates").
     */
    fun sendTopicNotification(topic: String, title: String, body: String) {
        if (!isFirebaseEnabled()) return

        val message = Message.builder()
            .setTopic(topic)
            .setNotification(
                Notification.builder()
                    .setTitle(title)
                    .setBody(body)
                    .build()
            )
            .putData("title", title)
            .putData("body", body)
            .build()

        try {
            val response = FirebaseMessaging.getInstance().send(message)
            logger.info("Sent topic message to $topic: $response")
        } catch (e: Exception) {
            logger.error("Error sending FCM topic message to $topic", e)
        }
    }

    /**
     * Robust multicast send for broadcasting to a list of specific tokens.
     * Batches requests (500 max) and cleans up any individual tokens that fail.
     */
    fun sendMulticastNotification(
        tokens: List<String>,
        title: String,
        body: String,
        data: Map<String, String> = emptyMap()
    ) {
        if (!isFirebaseEnabled()) return
        if (tokens.isEmpty()) return

        // Filter out empty/blank tokens before sending
        val validTokens = tokens.filter { it.isNotBlank() }
        if (validTokens.isEmpty()) return

        // FCM Multicast allows max 500 tokens per batch
        val batches = validTokens.chunked(500)

        batches.forEach { batchTokens ->
            val message = MulticastMessage.builder()
                .addAllTokens(batchTokens)
                .setNotification(
                    Notification.builder()
                        .setTitle(title)
                        .setBody(body)
                        .build()
                )
                .setAndroidConfig(
                    AndroidConfig.builder()
                        .setPriority(AndroidConfig.Priority.HIGH)
                        .setNotification(
                            AndroidNotification.builder()
                                .setChannelId("gces_hostel_channel")
                                .build()
                        )
                        .build()
                )
                .putAllData(data)
                .build()

            try {
                // sendEachForMulticast returns a BatchResponse containing results for every token
                val batchResponse = FirebaseMessaging.getInstance().sendEachForMulticast(message)
                handleBatchResponse(batchResponse, batchTokens)
            } catch (e: Exception) {
                logger.error("Critical error sending multicast batch", e)
            }
        }
    }

    // ==========================================
    // PRIVATE HELPER METHODS
    // ==========================================

    private fun isFirebaseEnabled(): Boolean {
        if (firebaseApp == null) {
            logger.warn("FirebaseApp is not initialized. Notification skipped.")
            return false
        }
        return true
    }

    /**
     * Handles exceptions for single-message sends.
     * If the token is invalid (UNREGISTERED), it removes it from the DB.
     */
    private fun handleFcmException(e: FirebaseMessagingException, token: String, userId: String?) {
        val errorCode = e.messagingErrorCode
        val httpCode = e.httpResponse?.statusCode ?: 0

        if (errorCode == MessagingErrorCode.UNREGISTERED ||
            errorCode == MessagingErrorCode.INVALID_ARGUMENT ||
            httpCode == 404
        ) {
            logger.warn(
                "FCM Token invalid ($errorCode / $httpCode). Removing from DB. Token ending in: ...${
                    token.takeLast(
                        6
                    )
                }"
            )
            // If we have userId, use it (faster), otherwise lookup by token
            if (userId != null) {
                invalidateTokenByUserId(userId, token)
            } else {
                invalidateTokenByValue(token)
            }
        } else {
            logger.error("FCM Error for user $userId: ${e.message}")
        }
    }

    /**
     * Analyzes the batch response from Multicast.
     * Identifies exactly which tokens failed and removes them.
     */
    private fun handleBatchResponse(response: BatchResponse, tokens: List<String>) {
        if (response.failureCount > 0) {
            val invalidTokens = mutableListOf<String>()

            // The response list order matches the token list order
            response.responses.forEachIndexed { index, sendResponse ->
                if (!sendResponse.isSuccessful) {
                    val exception = sendResponse.exception
                    if (exception is FirebaseMessagingException) {
                        if (exception.messagingErrorCode == MessagingErrorCode.UNREGISTERED ||
                            exception.messagingErrorCode == MessagingErrorCode.INVALID_ARGUMENT
                        ) {
                            invalidTokens.add(tokens[index])
                        }
                    }
                }
            }

            if (invalidTokens.isNotEmpty()) {
                logger.info("Cleaning up ${invalidTokens.size} invalid tokens from multicast batch.")
                invalidateTokensBatch(invalidTokens)
            }
        }
        logger.info("Multicast result - Success: ${response.successCount}, Failure: ${response.failureCount}")
    }

    @Transactional
    protected fun invalidateTokenByUserId(userId: String, token: String) {
        val user = userRepository.findById(userId).orElse(null)
        if (user != null && user.fcmToken == token) {
            user.fcmToken = null
            userRepository.save(user)
            logger.info("Invalidated token for user $userId")
        }
    }

    @Transactional
    protected fun invalidateTokenByValue(token: String) {
        try {
            val user = userRepository.findByFcmToken(token)
            if (user != null) {
                user.fcmToken = null
                userRepository.save(user)
                logger.info("Invalidated token via lookup: ...${token.takeLast(6)}")
            } else {
                logger.debug("Token invalidation requested but not found in DB: ...${token.takeLast(6)}")
            }
        } catch (e: Exception) {
            logger.error("Failed to invalidate token in DB", e)
        }
    }

    @Transactional
    protected fun invalidateTokensBatch(tokens: List<String>) {
        tokens.forEach { token -> invalidateTokenByValue(token) }
    }
}