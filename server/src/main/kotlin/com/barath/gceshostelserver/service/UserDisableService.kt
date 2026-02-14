package com.barath.gceshostelserver.service

import com.barath.common.dto.BulkDisableResponse
import com.barath.common.dto.DisableOption
import com.barath.common.dto.ToggleUserStatusResponse
import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.getStudentOrThrow
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Service for user enable/disable operations.
 * Refactored to eliminate code clones and utilize higher-order functions for bulk operations.
 */
@Service
class UserDisableService(
    private val userRepository: UserRepository,
    private val fcmService: FCMService,
    private val auditLogRepository: com.barath.gceshostelserver.repository.AdminAuditLogRepository
) {

    @Transactional
    fun toggleUserEnabled(
        adminId: String,
        targetUserId: String,
        enabled: Boolean,
        disableOption: DisableOption?,
        customDate: String?,
        reason: String?
    ): ToggleUserStatusResponse {
        val admin = userRepository.getStudentOrThrow(adminId)
        val targetUser = userRepository.getStudentOrThrow(targetUserId)

        // Permission check: HEAD or HEAD_DEPT
        if (admin.admin_level !in listOf("HEAD", "HEAD_DEPT")) {
            throw PermissionDeniedException("Only HEAD or HEAD_DEPT can enable/disable users")
        }

        // Scope validation
        if (admin.admin_level == "HEAD" && targetUser.gender != admin.gender) {
            throw PermissionDeniedException("Cannot disable user from different gender block")
        } else if (admin.admin_level == "HEAD_DEPT") {
            if (targetUser.dept != admin.dept || targetUser.year != admin.year || targetUser.gender != admin.gender) {
                throw PermissionDeniedException("Can only disable users within your own class")
            }
        }

        val disabledUntil = calculateDisabledUntil(enabled, disableOption, customDate)

        // Update user status
        targetUser.isEnabled = enabled
        targetUser.disabledUntil = disabledUntil
        targetUser.disableReason = if (!enabled) reason else null
        if (!enabled) targetUser.attendance = false

        userRepository.save(targetUser)

        // Audit log
        val auditLog = com.barath.gceshostelserver.data.entity.AdminAuditLog(
            actorId = adminId,
            targetId = targetUserId,
            actionType = if (enabled) "USER_ENABLED" else "USER_DISABLED",
            previousValue = if (enabled) "disabled" else "enabled",
            newValue = if (enabled) "enabled" else "disabled until ${disabledUntil ?: "manually changed"}",
            ipAddress = null
        )
        auditLogRepository.save(auditLog)

        // Send push notification
        sendStatusNotification(targetUserId, enabled, disabledUntil, reason)

        return ToggleUserStatusResponse(
            success = true,
            message = if (enabled) "User enabled successfully" else "User disabled successfully",
            isEnabled = enabled,
            disabledUntil = disabledUntil?.toString()
        )
    }

    @Transactional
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
            studentFilter = { it.dept == dept && it.year == year }
        )
    }

    @Transactional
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
            studentFilter = { it.year == year }
        )
    }

    @Transactional
    fun autoEnableExpiredUsers(): Int {
        val now = LocalDateTime.now()

        val usersToEnable = userRepository.findAllStudents().filter { student ->
            !student.isEnabled && student.disabledUntil != null && student.disabledUntil!! <= now
        }

        if (usersToEnable.isEmpty()) return 0

        usersToEnable.forEach { student ->
            student.isEnabled = true
            student.disabledUntil = null
            student.disableReason = null
            student.attendance = true
        }

        userRepository.saveAll(usersToEnable)

        usersToEnable.forEach { student ->
            sendStatusNotification(student.id, enabled = true, disabledUntil = null, reason = null)
        }

        return usersToEnable.size
    }

    // --- PRIVATE HELPER ABSTRACTIONS ---

    /**
     * Reusable logic for applying bulk database updates and logging based on a custom lambda filter.
     * Note: Ensure the parameter type in `studentFilter` matches the entity returned by `findAllStudents()`.
     */
    private fun performBulkDisable(
        adminId: String,
        enabled: Boolean,
        disableOption: DisableOption?,
        customDate: String?,
        reason: String?,
        scopeName: String,
        actionPrefix: String,
        studentFilter: (StudentEntity) -> Boolean
    ): BulkDisableResponse {
        val admin = userRepository.getStudentOrThrow(adminId)

        if (admin.admin_level != "HEAD") {
            throw PermissionDeniedException("Only HEAD can perform bulk disable operations")
        }

        val disabledUntil = calculateDisabledUntil(enabled, disableOption, customDate)

        val studentsToUpdate = userRepository.findAllStudents().filter { student ->
            student.gender == admin.gender && student.id != adminId && studentFilter(student)
        }

        if (studentsToUpdate.isEmpty()) {
            return BulkDisableResponse(true, 0, "No students found in $scopeName")
        }

        studentsToUpdate.forEach { student ->
            student.isEnabled = enabled
            student.disabledUntil = disabledUntil
            student.disableReason = if (!enabled) reason else null
            if (!enabled) student.attendance = false
        }

        userRepository.saveAll(studentsToUpdate)

        val auditLog = com.barath.gceshostelserver.data.entity.AdminAuditLog(
            actorId = adminId,
            targetId = "",
            actionType = if (enabled) "${actionPrefix}_ENABLED" else "${actionPrefix}_DISABLED",
            previousValue = scopeName,
            newValue = "${studentsToUpdate.size} students ${if (enabled) "enabled" else "disabled"}",
            ipAddress = null
        )
        auditLogRepository.save(auditLog)

        studentsToUpdate.forEach { student ->
            sendStatusNotification(student.id, enabled, disabledUntil, reason)
        }

        return BulkDisableResponse(
            success = true,
            affectedCount = studentsToUpdate.size,
            message = "${if (enabled) "Enabled" else "Disabled"} ${studentsToUpdate.size} students in $scopeName"
        )
    }

    /**
     * Centralized date parsing logic to prevent duplicated try-catch blocks.
     */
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

    /**
     * Standardized FCM payload generator to ensure all notifications map to the same data structure.
     */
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
            println("Failed to send notification to $targetUserId: ${e.message}")
        }
    }
}