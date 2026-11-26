package com.barath.gceshostelserver.service

import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.getOrThrow
import com.google.firebase.messaging.*
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionTemplate

@Service
class FCMService(
    private val userRepository: UserRepository,
    private val firebaseApp: com.google.firebase.FirebaseApp?,
    private val jdbcTemplate: org.springframework.jdbc.core.JdbcTemplate,
    private val transactionTemplate: TransactionTemplate
) {
    private val logger = LoggerFactory.getLogger(FCMService::class.java)


    @Transactional
    fun updateFcmToken(userId: String, token: String) {
        val user = userRepository.findByIdForUpdate(userId).orElseThrow {
            RuntimeException("User not found: $userId")
        }
        user.fcmToken = token
        userRepository.save(user)
        logger.info("Updated FCM token for user: $userId")
    }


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
                    .setPriority(AndroidConfig.Priority.HIGH)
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


    fun sendMulticastDataMessage(tokens: List<String>, data: Map<String, String>) {
        if (!isFirebaseEnabled()) return
        if (tokens.isEmpty()) return

        val validTokens = tokens.filter { it.isNotBlank() }
        if (validTokens.isEmpty()) return

        validTokens.chunked(500).forEach { batchTokens ->
            val message = MulticastMessage.builder()
                .addAllTokens(batchTokens)
                .setAndroidConfig(
                    AndroidConfig.builder()
                        .setPriority(AndroidConfig.Priority.HIGH)
                        .build()
                )
                .putAllData(data)
                .build()

            try {
                val batchResponse = FirebaseMessaging.getInstance().sendEachForMulticast(message)
                handleBatchResponse(batchResponse, batchTokens)
            } catch (e: Exception) {
                logger.error("Critical error sending multicast data batch", e)
            }
        }
    }


    fun sendTopicNotification(topic: String, title: String, body: String, data: Map<String, String> = emptyMap()) {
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
            .putAllData(data)
            .build()

        try {
            val response = FirebaseMessaging.getInstance().send(message)
            logger.info("Sent topic message to $topic: $response")
        } catch (e: Exception) {
            logger.error("Error sending FCM topic message to $topic", e)
        }
    }


    fun sendMulticastNotification(
        tokens: List<String>,
        title: String,
        body: String,
        data: Map<String, String> = emptyMap()
    ) {
        if (!isFirebaseEnabled()) return
        if (tokens.isEmpty()) return

        val validTokens = tokens.filter { it.isNotBlank() }
        if (validTokens.isEmpty()) return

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
                val batchResponse = FirebaseMessaging.getInstance().sendEachForMulticast(message)
                handleBatchResponse(batchResponse, batchTokens)
            } catch (e: Exception) {
                logger.error("Critical error sending multicast batch", e)
            }
        }
    }

    private fun isFirebaseEnabled(): Boolean {
        if (firebaseApp == null) {
            logger.warn("FirebaseApp is not initialized. Notification skipped.")
            return false
        }
        return true
    }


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
            if (userId != null) {
                invalidateTokenByUserId(userId, token)
            } else {
                invalidateTokenByValue(token)
            }
        } else {
            logger.error("FCM Error for user $userId: ${e.message}")
        }
    }


    private fun handleBatchResponse(response: BatchResponse, tokens: List<String>) {
        if (response.failureCount > 0) {
            val invalidTokens = mutableListOf<String>()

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

    protected fun invalidateTokenByUserId(userId: String, token: String) {
        transactionTemplate.execute {
            val user = userRepository.findById(userId).orElse(null)
            if (user != null && user.fcmToken == token) {
                user.fcmToken = null
                userRepository.save(user)
                logger.info("Invalidated token for user $userId")
            }
        }
    }

    protected fun invalidateTokenByValue(token: String) {
        try {
            transactionTemplate.execute {
                val user = userRepository.findByFcmToken(token)
                if (user != null) {
                    user.fcmToken = null
                    userRepository.save(user)
                    logger.info("Invalidated token via lookup: ...${token.takeLast(6)}")
                } else {
                    logger.debug("Token invalidation requested but not found in DB: ...${token.takeLast(6)}")
                }
            }
        } catch (e: Exception) {
            logger.error("Failed to invalidate token in DB", e)
        }
    }

    @Transactional
    protected fun invalidateTokensBatch(tokens: List<String>) {
        if (tokens.isEmpty()) return
        val placeholders = tokens.map { "?" }.joinToString(",")
        jdbcTemplate.update("UPDATE users SET fcm_token = NULL WHERE fcm_token IN ($placeholders)", *tokens.toTypedArray())
        logger.info("Invalidated {} FCM tokens in single batch", tokens.size)
    }
}