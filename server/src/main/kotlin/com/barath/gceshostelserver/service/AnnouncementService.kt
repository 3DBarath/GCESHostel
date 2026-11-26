package com.barath.gceshostelserver.service

import com.barath.common.config.AppConfig
import com.barath.common.data.AnnouncementLevel
import com.barath.common.dto.AnnouncementPagedResponse
import com.barath.common.dto.AnnouncementRequest
import com.barath.common.dto.AnnouncementResponse
import com.barath.common.exception.PermissionDeniedException
import com.barath.gceshostelserver.data.entity.AnnouncementEntity
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.data.mapper.toDomain
import com.barath.gceshostelserver.repository.AnnouncementRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.getOrThrow
import com.barath.gceshostelserver.util.AfterCommitExecutor
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class AnnouncementService(
    private val announcementRepository: AnnouncementRepository,
    private val userRepository: UserRepository,
    private val fcmService: FCMService,
    private val afterCommitExecutor: AfterCommitExecutor
) {

    @Transactional
    fun sendAnnouncement(senderId: String, request: AnnouncementRequest): String {

        val user = userRepository.getOrThrow(senderId, "User").toDomain()
        val caps = user.permission.announcementCapabilities

        if (!caps.canSend) {
            throw PermissionDeniedException("Permission Denied: You cannot send announcements.")
        }

        if (caps.sendAccessControl == AnnouncementLevel.ALL && request.level != AnnouncementLevel.ALL) {
            throw PermissionDeniedException("Permission Denied: You can only send 'ALL' (Broadcast) announcements.")
        }


        val entity = AnnouncementEntity(
            userId = senderId,
            title = request.title,
            message = request.message,
            level = request.level,
            targetDept = request.targetFilters.dept,
            targetYear = request.targetFilters.year,
            targetGender = request.targetFilters.gender,
            targetClass = request.targetFilters.studentClass
        )
        announcementRepository.save(entity)


        // Schedule notifications after transaction commit — FCM network failure must not roll back the announcement
        afterCommitExecutor.execute {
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
                    // No notification for NONE level
                }
            }
        }

        return "Announcement Sent Successfully"
    }

    @Transactional(readOnly = true)
    fun getAnnouncements(
        userId: String,
        page: Int = 0,
        size: Int = 20
    ): AnnouncementPagedResponse {
        val user = userRepository.getOrThrow(userId, "User").toDomain()

        var dept: String? = null
        var year: String? = null
        var gender: String? = null

        val studentEntity = userRepository.findByIdentifier(userId)
        if (studentEntity is StudentEntity) {
            dept = studentEntity.dept
            year = studentEntity.year.toString()
            gender = studentEntity.gender
        }

        val pageable = PageRequest.of(page, size.coerceIn(1, 100), Sort.by(Sort.Direction.DESC, "timestamp"))
        val announcementPage = announcementRepository.findFilteredAnnouncements(userId, dept, year, gender, pageable)

        val announcements = announcementPage.content.map { entity ->
            AnnouncementResponse(
                id = entity.id,
                title = entity.title,
                message = entity.message,
                date = java.time.Instant.ofEpochMilli(entity.timestamp).toString(),
                senderName = "Admin",
                level = entity.level
            )
        }

        return AnnouncementPagedResponse(
            announcements = announcements,
            page = announcementPage.number,
            size = announcementPage.size,
            totalItems = announcementPage.totalElements,
            totalPages = announcementPage.totalPages,
            hasNext = announcementPage.hasNext()
        )
    }
}
