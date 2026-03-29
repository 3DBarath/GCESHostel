package com.barath.gceshostelserver.service

import com.barath.common.config.AppConfig
import com.barath.common.data.AnnouncementLevel
import com.barath.common.dto.AnnouncementRequest
import com.barath.common.exception.PermissionDeniedException
import com.barath.gceshostelserver.data.entity.AnnouncementEntity
import com.barath.gceshostelserver.data.mapper.toDomain
import com.barath.gceshostelserver.repository.AnnouncementRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.getOrThrow
import org.springframework.stereotype.Service

@Service
class AnnouncementService(
    private val announcementRepository: AnnouncementRepository,
    private val userRepository: UserRepository,
    private val fcmService: FCMService
) {

    fun sendAnnouncement(request: AnnouncementRequest): String {

        val user = userRepository.getOrThrow(request.userId, "User").toDomain()
        val caps = user.permission.announcementCapabilities

        if (!caps.canSend) {
            throw PermissionDeniedException("Permission Denied: You cannot send announcements.")
        }

        if (caps.sendAccessControl == AnnouncementLevel.ALL && request.level != AnnouncementLevel.ALL) {
            throw PermissionDeniedException("Permission Denied: You can only send 'ALL' (Broadcast) announcements.")
        }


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


        when (request.level) {
            AnnouncementLevel.ALL -> {
                fcmService.sendTopicNotification(
                    topic = AppConfig.TOPIC_ANNOUNCEMENTS_ALL,
                    title = request.title,
                    body = request.message
                )
            }

            AnnouncementLevel.FULL -> {
                val yearInt = request.targetFilters.year?.toIntOrNull()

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

            }
        }

        return "Announcement Sent Successfully"
    }

    fun getAnnouncements(userId: String): List<com.barath.common.dto.AnnouncementResponse> {
        val user = userRepository.getOrThrow(userId, "User").toDomain()


        var dept: String? = null
        var year: String? = null
        var gender: String? = null

        val studentEntity = userRepository.findByIdentifier(userId)
        if (studentEntity is com.barath.gceshostelserver.data.entity.StudentEntity) {
            dept = studentEntity.dept
            year = studentEntity.year.toString()
            gender = studentEntity.gender
        }


        val allAnnouncements = announcementRepository.findAll()

        return allAnnouncements.filter { entity ->
            val matchLevel = when (entity.level) {
                AnnouncementLevel.ALL -> true
                AnnouncementLevel.NONE -> false
                AnnouncementLevel.FULL -> {


                    val matchesDept = entity.targetDept.isNullOrBlank() || entity.targetDept == dept
                    val matchesYear = entity.targetYear.isNullOrBlank() || entity.targetYear == year
                    val matchesGender = entity.targetGender.isNullOrBlank() || entity.targetGender == gender

                    matchesDept && matchesYear && matchesGender
                }
            }

            matchLevel || entity.userId == userId
        }.map { entity ->
            com.barath.common.dto.AnnouncementResponse(
                id = entity.id,
                title = entity.title,
                message = entity.message,
                date = java.time.Instant.ofEpochMilli(entity.timestamp).toString(),
                senderName = "Admin",
                level = entity.level
            )
        }.sortedByDescending { it.id }
    }
}
