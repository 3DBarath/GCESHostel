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

    fun getAnnouncements(userId: String): List<com.barath.common.dto.AnnouncementResponse> {
        val userEntity = userRepository.findById(userId).orElseThrow { Exception("User not found") }
        val user = userEntity.toDomain()
        
        // Find Student details if available
        var dept: String? = null
        var year: String? = null
        var gender: String? = null

        val student = userRepository.findAllStudents().find { it.id == userId }
        if(student != null) {
            dept = student.dept
            year = student.year.toString()
            gender = student.gender
        }

        // Fetch all announcements and filter in memory (or use a complex Custom Query)
        // For simplicity, fetching all and filtering in Kotlin. Ideally, use @Query.
        val allAnnouncements = announcementRepository.findAll()

        return allAnnouncements.filter { entity ->
            val matchLevel = when (entity.level) {
                AnnouncementLevel.ALL -> true
                AnnouncementLevel.NONE -> false
                AnnouncementLevel.FULL -> {
                    // Check logic: If filter is present in entity, User must match it.
                    // If filter is null in entity, it targets everyone in that category.
                    
                    val matchesDept = entity.targetDept.isNullOrBlank() || entity.targetDept == dept
                    val matchesYear = entity.targetYear.isNullOrBlank() || entity.targetYear == year
                    val matchesGender = entity.targetGender.isNullOrBlank() || entity.targetGender == gender
                    
                    matchesDept && matchesYear && matchesGender
                }
            }
             // Also show announcements created by the user themselves
            matchLevel || entity.userId == userId
        }.map { entity ->
             com.barath.common.dto.AnnouncementResponse(
                id = entity.id,
                title = entity.title,
                message = entity.message,
                date = java.time.Instant.ofEpochMilli(entity.timestamp).toString(),
                senderName = "Admin", // TODO: Fetch real sender name if needed
                level = entity.level
            )
        }.sortedByDescending { it.id }
    }
}
