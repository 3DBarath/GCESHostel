package com.barath.gceshostelserver.service

import com.barath.gceshostelserver.repository.UserRepository
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.Message
import com.google.firebase.messaging.Notification
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service

@Service
class FCMService(
    private val userRepository: UserRepository,
    private val firebaseApp: com.google.firebase.FirebaseApp? // Can be null if config fails
) {
    private val logger = LoggerFactory.getLogger(FCMService::class.java)

    fun updateFcmToken(userId: String, token: String) {
        val user = userRepository.findById(userId).orElseThrow { Exception("User not found") }
        user.fcmToken = token
        userRepository.save(user)
        logger.info("Updated FCM token for user: $userId")
    }

    fun sendNotification(targetUserId: String, title: String, body: String) {
        if (firebaseApp == null) {
            logger.warn("Firebase not initialized. Skipping notification to $targetUserId")
            return
        }

        val user = userRepository.findById(targetUserId).orElseThrow { Exception("User not found") }
        val token = user.fcmToken ?: throw Exception("User has no FCM token")

        val message = Message.builder()
            .setToken(token)
            .setNotification(
                Notification.builder()
                    .setTitle(title)
                    .setBody(body)
                    .build()
            )
            .putData("click_action", "FLUTTER_NOTIFICATION_CLICK") // Optional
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
}
