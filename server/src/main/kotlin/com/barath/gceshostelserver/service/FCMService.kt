package com.barath.gceshostelserver.service

import com.barath.common.exception.ResourceNotFoundException
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.getOrThrow
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.Message
import com.google.firebase.messaging.Notification
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service

@Service
class FCMService(
    private val userRepository: UserRepository,
    private val firebaseApp: com.google.firebase.FirebaseApp?
) {
    private val logger = LoggerFactory.getLogger(FCMService::class.java)

    fun updateFcmToken(userId: String, token: String) {
        val user = userRepository.getOrThrow(userId, "User")
        user.fcmToken = token
        userRepository.save(user)
        logger.info("Updated FCM token for user: $userId")
    }

    fun sendNotification(targetUserId: String, title: String, body: String) {
        if (firebaseApp == null) {
            logger.warn("Firebase not initialized. Skipping notification to $targetUserId")
            return
        }

        val user = userRepository.getOrThrow(targetUserId, "User")
        val token = user.fcmToken ?: throw ResourceNotFoundException("FCM Token", targetUserId)

        val message = Message.builder()
            .setToken(token)
            .setNotification(
                Notification.builder()
                    .setTitle(title)
                    .setBody(body)
                    .build()
            )
            .putData("click_action", "") // Optional
            .build()

        try {
            val response = FirebaseMessaging.getInstance().send(message)
            logger.info("Successfully sent message: $response")
        } catch (e: Exception) {
            logger.error("Error sending FCM message", e)
            throw e
        }
    }

    fun sendTopicNotification(topic: String, title: String, body: String) {
        if (firebaseApp == null) {
            logger.warn("Firebase not initialized. Skipping topic notification: $topic")
            return
        }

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
            logger.info("Successfully sent topic message to $topic: $response")
        } catch (e: Exception) {
            logger.error("Error sending FCM topic message", e)
            // Functionality is optional to the main flow, so we log but don't rethrow blocking errors if needed.
            // But usually, we want to know if it failed.
        }
    }

    /**
     * Send data-only notification (no visible notification, only data payload)
     * Used for triggering actions like forced logout
     */
    fun sendDataNotification(targetUserId: String, data: Map<String, String>) {
        if (firebaseApp == null) {
            logger.warn("Firebase not initialized. Skipping data notification")
            return
        }

        val user = userRepository.getOrThrow(targetUserId, "User")
        val token = user.fcmToken ?: run {
            logger.warn("No FCM token for user $targetUserId")
            return
        }

        val message = Message.builder()
            .setToken(token)
            .putAllData(data)
            .setAndroidConfig(
                com.google.firebase.messaging.AndroidConfig.builder()
                    .setPriority(com.google.firebase.messaging.AndroidConfig.Priority.HIGH)
                    .build()
            )
            .build()

        try {
            val response = FirebaseMessaging.getInstance().send(message)
            logger.info("Successfully sent data notification: $response")
        } catch (e: Exception) {
            logger.error("Error sending data notification", e)
            throw e
        }
    }


    fun sendMulticastNotification(
        tokens: List<String>,
        title: String,
        body: String,
        data: Map<String, String> = emptyMap()
    ) {
        if (firebaseApp == null) {
            logger.warn("Firebase not initialized. Skipping multicast.")
            return
        }
        if (tokens.isEmpty()) return

        // FCM MulticastMessage supports up to 500 tokens per batch. 
        // We should handle batching if list is large.

        val batches = tokens.chunked(500)

        batches.forEach { batchTokens ->
            val message = com.google.firebase.messaging.MulticastMessage.builder()
                .addAllTokens(batchTokens)
                .setNotification(
                    Notification.builder()
                        .setTitle(title)
                        .setBody(body)
                        .build()
                )
                .setAndroidConfig(
                    com.google.firebase.messaging.AndroidConfig.builder()
                        .setNotification(
                            com.google.firebase.messaging.AndroidNotification.builder()
                                .setChannelId("gces_hostel_channel")
                                .build()
                        )
                        .build()
                )
                .putAllData(data)
                .build()

            try {
                val response = FirebaseMessaging.getInstance().sendEachForMulticast(message)
                logger.info("Sent multicast to ${batchTokens.size} tokens. Success: ${response.successCount}, Failure: ${response.failureCount}")
            } catch (e: Exception) {
                logger.error("Error sending multicast FCM", e)
            }
        }
    }
}
