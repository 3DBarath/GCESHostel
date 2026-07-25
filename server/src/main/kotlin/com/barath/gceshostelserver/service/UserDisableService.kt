package com.barath.gceshostelserver.service

import com.barath.common.dto.BulkDisableResponse
import com.barath.common.dto.DisableOption
import com.barath.common.dto.ToggleUserStatusResponse
import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.getOrThrow
import com.barath.gceshostelserver.repository.getStudentOrThrow
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter


@Service
class UserDisableService(
    private val userRepository: UserRepository,
    private val fcmService: FCMService,
    private val auditLogRepository: com.barath.gceshostelserver.repository.AdminAuditLogRepository,
    private val transactionTemplate: TransactionTemplate
) {
    private val log = LoggerFactory.getLogger(UserDisableService::class.java)

    fun toggleUserEnabled(
        adminId: String,
        targetUserId: String,
        enabled: Boolean,
        disableOption: DisableOption?,
        customDate: String?,
        reason: String?
    ): ToggleUserStatusResponse {
        val resultPair = transactionTemplate.execute {
            val admin = userRepository.getOrThrow(adminId, "User")
            val targetUser = userRepository.getStudentOrThrow(targetUserId) // Target is still Student

            val role = admin.role ?: "NONE"
            val isStaff = role.startsWith("STAFF")
            val isStudentAdmin = role in listOf("HEAD", "HEAD_DEPT", "DEV_ADMIN")

            if (!isStaff && !isStudentAdmin) {
                throw PermissionDeniedException("Insufficient permissions to enable/disable users")
            }
            if (role == "STAFF_WARDEN" || role == "STAFF_NORMAL") {
                throw PermissionDeniedException("Wardens and Normal staff cannot enable/disable users")
            }

            if (admin is com.barath.gceshostelserver.data.entity.StudentEntity) {
                if (role == "HEAD" && targetUser.gender != admin.gender && role != "DEV_ADMIN") {
                    throw PermissionDeniedException("Cannot disable user from different gender block")
                } else if (role == "HEAD_DEPT") {
                    if (targetUser.dept != admin.dept || targetUser.year != admin.year || targetUser.gender != admin.gender) {
                        throw PermissionDeniedException("Can only disable users within your own class")
                    }
                }
            }
            // Staff are allowed to disable any student (role-based restrictions can be added here if needed)

            if (targetUser.role == "HEAD" || targetUser.role == "DEV_ADMIN") {
                throw PermissionDeniedException("Cannot disable HEAD or DEV_ADMIN users")
            }

            val computedDisabledUntil = calculateDisabledUntil(enabled, disableOption, customDate)


            targetUser.isEnabled = enabled
            targetUser.disabledUntil = computedDisabledUntil
            targetUser.disableReason = if (!enabled) reason else null
            if (!enabled) targetUser.attendance = false

            userRepository.save(targetUser)


            val auditLog = com.barath.gceshostelserver.data.entity.AdminAuditLog(
                actorId = adminId,
                targetId = targetUserId,
                actionType = if (enabled) "USER_ENABLED" else "USER_DISABLED",
                previousValue = if (enabled) "disabled" else "enabled",
                newValue = if (enabled) "enabled" else "disabled until ${computedDisabledUntil ?: "manually changed"}",
                ipAddress = null
            )
            auditLogRepository.save(auditLog)

            Pair(
                ToggleUserStatusResponse(
                    success = true,
                    message = if (enabled) "User enabled successfully" else "User disabled successfully",
                    isEnabled = enabled,
                    disabledUntil = computedDisabledUntil?.toString()
                ), computedDisabledUntil
            )
        } ?: throw IllegalStateException("Transaction returned null when toggling user status")
        val response = resultPair.first
        val disabledUntil = resultPair.second


        sendStatusNotification(targetUserId, enabled, disabledUntil, reason)

        return response
    }

    fun disableClass(
        adminId: String,
        dept: String,
        year: Int,
        enabled: Boolean,
        disableOption: DisableOption?,
        customDate: String?,
        reason: String?
    ): BulkDisableResponse {
        return performBulkDisable(
            adminId = adminId,
            enabled = enabled,
            disableOption = disableOption,
            customDate = customDate,
            reason = reason,
            scopeName = "$dept Year $year",
            actionPrefix = "BULK_CLASS",
            dept = dept,
            year = year,
            gender = null
        )
    }

    fun disableYear(
        adminId: String,
        year: Int,
        enabled: Boolean,
        disableOption: DisableOption?,
        customDate: String?,
        reason: String?
    ): BulkDisableResponse {
        return performBulkDisable(
            adminId = adminId,
            enabled = enabled,
            disableOption = disableOption,
            customDate = customDate,
            reason = reason,
            scopeName = "Year $year",
            actionPrefix = "BULK_YEAR",
            dept = null,
            year = year,
            gender = null
        )
    }

    fun autoEnableExpiredUsers(): Int {
        val now = LocalDateTime.now()

        val usersToEnable = transactionTemplate.execute {
            val users = userRepository.findExpiredStudents(now)
            if (users.isEmpty()) return@execute emptyList()

            // Perform single atomic SQL update for speed instead of iterating saveAll()
            userRepository.bulkEnableExpiredStudents(now)

            users // return the list to send push notifications
        } ?: emptyList()

        if (usersToEnable.isEmpty()) return 0

        usersToEnable.forEach { student ->
            sendStatusNotification(student.id, enabled = true, disabledUntil = null, reason = null)
        }

        return usersToEnable.size
    }


    private fun performBulkDisable(
        adminId: String,
        enabled: Boolean,
        disableOption: DisableOption?,
        customDate: String?,
        reason: String?,
        scopeName: String,
        actionPrefix: String,
        dept: String?,
        year: Int?,
        gender: String?
    ): BulkDisableResponse {


        val result = transactionTemplate.execute {
            val admin = userRepository.getOrThrow(adminId, "User")
            val role = admin.role ?: "NONE"

            if (role != "HEAD" && role != "STAFF_ADMIN" && role != "DEV_ADMIN") {
                throw PermissionDeniedException("Only HEAD or Admin Staff can perform bulk disable operations")
            }

            val targetGender =
                if (admin is com.barath.gceshostelserver.data.entity.StudentEntity) admin.gender else null

            val studentsToUpdate = userRepository.findStudentsForBulkUpdate(
                gender = targetGender,
                dept = dept,
                year = year
            ).filter { it.role != "HEAD" && it.role != "DEV_ADMIN" }

            if (studentsToUpdate.isEmpty()) {
                return@execute Triple(0, emptyList<String>(), null)
            }

            val disabledUntil = calculateDisabledUntil(enabled, disableOption, customDate)

            studentsToUpdate.forEach { student ->
                student.isEnabled = enabled
                student.disabledUntil = disabledUntil
                student.disableReason = if (!enabled) reason else null
                if (!enabled) student.attendance = false
            }

            userRepository.saveAll(studentsToUpdate)

            val auditLog = com.barath.gceshostelserver.data.entity.AdminAuditLog(
                actorId = adminId,
                targetId = null,
                actionType = if (enabled) "${actionPrefix}_ENABLED" else "${actionPrefix}_DISABLED",
                previousValue = scopeName,
                newValue = "${studentsToUpdate.size} students ${if (enabled) "enabled" else "disabled"}",
                ipAddress = null
            )
            auditLogRepository.save(auditLog)


            Triple(studentsToUpdate.size, studentsToUpdate.map { it.id }, disabledUntil)
        } ?: throw IllegalStateException("Transaction returned null when disabling class")

        val affectedCount = result.first
        val studentIds = result.second
        val disabledUntil = result.third

        if (affectedCount == 0) {
            return BulkDisableResponse(true, 0, "No students found in $scopeName")
        }


        studentIds.forEach { studentId ->
            sendStatusNotification(studentId, enabled, disabledUntil, reason)
        }

        return BulkDisableResponse(
            success = true,
            affectedCount = affectedCount,
            message = "${if (enabled) "Enabled" else "Disabled"} $affectedCount students in $scopeName"
        )
    }


    private fun calculateDisabledUntil(
        enabled: Boolean,
        disableOption: DisableOption?,
        customDate: String?
    ): LocalDateTime? {
        if (enabled) return null

        return when (disableOption) {
            DisableOption.CUSTOM -> {
                if (customDate.isNullOrBlank()) {
                    throw ValidationException("Custom date required when using CUSTOM disable option")
                }
                try {
                    LocalDateTime.parse(customDate, DateTimeFormatter.ISO_DATE_TIME)
                } catch (e: Exception) {
                    throw ValidationException("Invalid date format. Use ISO 8601 format")
                }
            }

            DisableOption.UNTIL_CHANGED -> null
            null -> throw ValidationException("Disable option required when disabling users")
        }
    }


    private fun sendStatusNotification(
        targetUserId: String,
        enabled: Boolean,
        disabledUntil: LocalDateTime?,
        reason: String?
    ) {
        try {
            val title = if (enabled) "Account Enabled" else "Account Disabled"
            val body = if (enabled) {
                "Your account has been re-enabled"
            } else {
                reason ?: "Your account has been disabled"
            }

            fcmService.sendDataNotification(
                targetUserId = targetUserId,
                data = mapOf(
                    "action" to if (enabled) "ACCOUNT_ENABLED" else "ACCOUNT_DISABLED",
                    "isEnabled" to enabled.toString(),
                    "disabledUntil" to (disabledUntil?.toString() ?: ""),
                    "reason" to (reason ?: ""),
                    "title" to title,
                    "body" to body
                )
            )

            fcmService.sendNotification(
                targetUserId = targetUserId,
                title = title,
                body = body
            )
        } catch (e: Exception) {
            log.warn("Failed to send notification to {}: {}", targetUserId, e.message)
        }
    }
}