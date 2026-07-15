package com.barath.gceshostelserver.event

import com.barath.common.data.ComplaintType
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.service.FCMService
import com.barath.gceshostelserver.sse.SseEmitterManager
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionalEventListener
import org.springframework.transaction.annotation.Transactional

@Component
class ComplaintEventListener(
    private val userRepository: UserRepository,
    private val fcmService: FCMService,
    private val sseEmitterManager: SseEmitterManager
) {

    private val logger = LoggerFactory.getLogger(ComplaintEventListener::class.java)

    @Async
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    @TransactionalEventListener
    fun onComplaintCreated(event: ComplaintCreatedEvent) {
        try {
            val tokens = when (event.complaintType) {
                ComplaintType.MISSING_ITEM, ComplaintType.FLOOR -> {
                    // Notify all students in the same year
                    userRepository.findFcmTokensByCriteria(
                        dept = null,
                        year = event.studentYear,
                        gender = null
                    )
                }
                ComplaintType.ELECTRIC -> {
                    // Notify only Electricians
                    userRepository.findStaffByRolePrefix("STAFF_ELECTRITION")
                        .mapNotNull { it.fcmToken }
                }
                else -> {
                    // Standard maintenance/admin notification
                    userRepository.findStaffByFourRolePrefixes(
                        "STAFF_ADMIN", "STAFF_MAINTENANCE", "DEV_ADMIN", "HEAD"
                    ).mapNotNull { it.fcmToken }
                }
            }.filter { it.isNotBlank() }.distinct()

            if (tokens.isNotEmpty()) {
                val title = if (event.complaintType == ComplaintType.MISSING_ITEM)
                    "Missing Item Reported"
                else
                    "New Complaint Raised"

                val body = if (event.complaintType == ComplaintType.MISSING_ITEM)
                    "A missing item has been reported in your year by ${event.studentName}."
                else
                    "${event.studentName} raised a new ${event.complaintType.name} complaint."

                fcmService.sendMulticastNotification(
                    tokens = tokens,
                    title = title,
                    body = body,
                    data = mapOf("action" to "NEW_COMPLAINT", "type" to event.complaintType.name)
                )
            }

            // Push real-time event to connected SSE clients
            val ssePayload = """{
                "type": "NEW_COMPLAINT",
                "complaintType": "${event.complaintType.name}",
                "studentName": "${event.studentName}",
                "studentYear": ${event.studentYear},
                "description": "${event.complaintDescription.replace("\"", "\\\"")}"
            }""".trimIndent()

            sseEmitterManager.broadcast("complaint", ssePayload)
        } catch (e: Exception) {
            logger.error("Failed to send FCM notification for complaint from ${event.studentId}", e)
        }
    }
}
