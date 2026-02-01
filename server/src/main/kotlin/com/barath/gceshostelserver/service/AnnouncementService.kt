package com.barath.gceshostelserver.service

import com.barath.common.data.AnnouncementLevel
import com.barath.common.dto.AnnouncementRequest
import com.barath.gceshostelserver.data.entity.AnnouncementEntity
import com.barath.gceshostelserver.data.mapper.toDomain
import com.barath.gceshostelserver.repository.AnnouncementRepository
import com.barath.gceshostelserver.repository.UserRepository
import org.springframework.stereotype.Service

@Service
class AnnouncementService(
    private val announcementRepository: AnnouncementRepository,
    private val userRepository: UserRepository,
    private val fcmService: FCMService
) {

    fun sendAnnouncement(request: AnnouncementRequest): String {
        // 0. Validate Permissions
        val userEntity = userRepository.findById(request.userId).orElseThrow { Exception("User not found") }
        val user = userEntity.toDomain()
        val caps = user.permission.announcementCapabilities

        if (!caps.canSend) {
            throw Exception("Permission Denied: You cannot send announcements.")
        }

        if (caps.sendAccessControl == AnnouncementLevel.ALL && request.level != AnnouncementLevel.ALL) {
            throw Exception("Permission Denied: You can only send 'ALL' (Broadcast) announcements.")
        }

        // 1. Save to Database
        val entity = AnnouncementEntity(
            userId = request.userId,
            title = request.title,
            message = request.message,
            level = request.level,
            targetDept = request.targetFilters.dept,
            targetYear = request.targetFilters.year,
            targetGender = request.targetFilters.gender,
            targetClass = request.targetFilters.studentClass
        )
        announcementRepository.save(entity)

        // 2. Dispatch Notification
        when (request.level) {
            AnnouncementLevel.ALL -> {
                fcmService.sendTopicNotification(
                    topic = "announcements_all",
                    title = request.title,
                    body = request.message
                )
            }

            AnnouncementLevel.FULL -> {
                val yearInt = request.targetFilters.year?.toIntOrNull()
                // Retrieve tokens for filtered users
                val tokens = userRepository.findFcmTokensByCriteria(
                    dept = request.targetFilters.dept,
                    year = yearInt,
                    gender = request.targetFilters.gender
                )

                if (tokens.isNotEmpty()) {
                    fcmService.sendMulticastNotification(
                        tokens = tokens,
                        title = request.title,
                        body = request.message
                    )
                }
            }

            AnnouncementLevel.NONE -> {
                // Just saved to DB, no notification
            }
        }

        return "Announcement Sent Successfully"
    }
}
