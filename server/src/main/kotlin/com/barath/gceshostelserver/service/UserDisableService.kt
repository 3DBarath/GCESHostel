package com.barath.gceshostelserver.service

import com.barath.common.dto.BulkDisableResponse
import com.barath.common.dto.DisableOption
import com.barath.common.dto.ToggleUserStatusResponse
import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.getStudentOrThrow
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Service for user enable/disable operations
 */
@Service
class UserDisableService(
    private val userRepository: UserRepository,
    private val fcmService: FCMService,
    private val auditLogRepository: com.barath.gceshostelserver.repository.AdminAuditLogRepository
) {

    /**
     * Toggle individual user enabled status
     */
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
        if (admin.admin_level == "HEAD") {
            // HEAD can disable any user in same gender
            if (targetUser.gender != admin.gender) {
                throw PermissionDeniedException("Cannot disable user from different gender block")
            }
        } else if (admin.admin_level == "HEAD_DEPT") {
            // HEAD_DEPT can only disable users in their class
            if (targetUser.dept != admin.dept ||
                targetUser.year != admin.year ||
                targetUser.gender != admin.gender
            ) {
                throw PermissionDeniedException("Can only disable users within your own class")
            }
        }

        // Calculate disabledUntil based on option
        val disabledUntil: LocalDateTime? = if (!enabled) {
            when (disableOption) {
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
                null -> throw ValidationException("Disable option required when disabling user")
            }
        } else {
            null
        }

        // Update user status
        targetUser.isEnabled = enabled
        targetUser.disabledUntil = disabledUntil
        targetUser.disableReason = if (!enabled) reason else null

        // If disabling, mark attendance as false
        if (!enabled) {
            targetUser.attendance = false
        }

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
        try {
            if (targetUser.fcmToken != null) {
                val title = if (enabled) "Account Enabled" else "Account Disabled"
                val body = if (enabled) {
                    "Your account has been re-enabled by your admin"
                } else {
                    reason ?: "Your account has been disabled by your admin"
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
            }
        } catch (e: Exception) {
            // Log but don't fail the operation
            println("Failed to send notification to $targetUserId: ${e.message}")
        }

        return ToggleUserStatusResponse(
            success = true,
            message = if (enabled) "User enabled successfully" else "User disabled successfully",
            isEnabled = enabled,
            disabledUntil = disabledUntil?.toString()
        )
    }

    /**
     * Disable entire class (dept + year, both genders)
     * Only HEAD can use this
     */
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
        val admin = userRepository.getStudentOrThrow(adminId)

        // Only HEAD can do bulk operations
        if (admin.admin_level != "HEAD") {
            throw PermissionDeniedException("Only HEAD can perform bulk disable operations")
        }

        // Calculate disabledUntil
        val disabledUntil: LocalDateTime? = if (!enabled) {
            when (disableOption) {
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
        } else {
            null
        }

        // Find all students in class (both genders)
        val studentsToUpdate = userRepository.findAllStudents()
            .filter { student ->
                student.dept == dept &&
                        student.year == year &&
                        student.gender == admin.gender && // Restrict to same gender block
                        student.id != adminId // Prevent disabling self
            }

        if (studentsToUpdate.isEmpty()) {
            return BulkDisableResponse(
                success = true,
                affectedCount = 0,
                message = "No students found in $dept Year $year"
            )
        }

        // Update all students
        studentsToUpdate.forEach { student ->
            student.isEnabled = enabled
            student.disabledUntil = disabledUntil
            student.disableReason = if (!enabled) reason else null

            if (!enabled) {
                student.attendance = false
            }
        }

        userRepository.saveAll(studentsToUpdate)

        // Audit log
        val auditLog = com.barath.gceshostelserver.data.entity.AdminAuditLog(
            actorId = adminId,
            targetId = "",
            actionType = if (enabled) "BULK_CLASS_ENABLED" else "BULK_CLASS_DISABLED",
            previousValue = "$dept Year $year",
            newValue = "${studentsToUpdate.size} students ${if (enabled) "enabled" else "disabled"}",
            ipAddress = null
        )
        auditLogRepository.save(auditLog)

        // Send notifications
        studentsToUpdate.forEach { student ->
            try {
                if (student.fcmToken != null) {
                    val title = if (enabled) "Account Enabled" else "Account Disabled"
                    val body = if (enabled) {
                        "Your account has been re-enabled"
                    } else {
                        reason ?: "Your account has been disabled"
                    }

                    fcmService.sendDataNotification(
                        targetUserId = student.id,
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
                        targetUserId = student.id,
                        title = title,
                        body = body
                    )
                }
            } catch (e: Exception) {
                println("Failed to send notification to ${student.id}: ${e.message}")
            }
        }

        return BulkDisableResponse(
            success = true,
            affectedCount = studentsToUpdate.size,
            message = "${if (enabled) "Enabled" else "Disabled"} ${studentsToUpdate.size} students in $dept Year $year"
        )
    }

    /**
     * Disable entire year (all depts, both genders)
     * Only HEAD can use this
     */
    @Transactional
    fun disableYear(
        adminId: String,
        year: Int,
        enabled: Boolean,
        disableOption: DisableOption?,
        customDate: String?,
        reason: String?
    ): BulkDisableResponse {
        val admin = userRepository.getStudentOrThrow(adminId)

        // Only HEAD can do bulk operations
        if (admin.admin_level != "HEAD") {
            throw PermissionDeniedException("Only HEAD can perform bulk disable operations")
        }

        // Calculate disabledUntil
        val disabledUntil: LocalDateTime? = if (!enabled) {
            when (disableOption) {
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
        } else {
            null
        }

        // Find all students in year (all depts, same gender block)
        val studentsToUpdate = userRepository.findAllStudents()
            .filter { student ->
                student.year == year &&
                        student.gender == admin.gender && // Restrict to same gender block
                         student.id != adminId // Prevent disabling self
            }

        if (studentsToUpdate.isEmpty()) {
            return BulkDisableResponse(
                success = true,
                affectedCount = 0,
                message = "No students found in Year $year"
            )
        }

        // Update all students
        studentsToUpdate.forEach { student ->
            student.isEnabled = enabled
            student.disabledUntil = disabledUntil
            student.disableReason = if (!enabled) reason else null

            if (!enabled) {
                student.attendance = false
            }
        }

        userRepository.saveAll(studentsToUpdate)

        // Audit log
        val auditLog = com.barath.gceshostelserver.data.entity.AdminAuditLog(
            actorId = adminId,
            targetId = "",
            actionType = if (enabled) "BULK_YEAR_ENABLED" else "BULK_YEAR_DISABLED",
            previousValue = "Year $year",
            newValue = "${studentsToUpdate.size} students ${if (enabled) "enabled" else "disabled"}",
            ipAddress = null
        )
        auditLogRepository.save(auditLog)

        // Send notifications
        studentsToUpdate.forEach { student ->
            try {
                if (student.fcmToken != null) {
                    val title = if (enabled) "Account Enabled" else "Account Disabled"
                    val body = if (enabled) {
                        "Your account has been re-enabled"
                    } else {
                        reason ?: "Your account has been disabled"
                    }

                    fcmService.sendDataNotification(
                        targetUserId = student.id,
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
                        targetUserId = student.id,
                        title = title,
                        body = body
                    )
                }
            } catch (e: Exception) {
                println("Failed to send notification to ${student.id}: ${e.message}")
            }
        }

        return BulkDisableResponse(
            success = true,
            affectedCount = studentsToUpdate.size,
            message = "${if (enabled) "Enabled" else "Disabled"} ${studentsToUpdate.size} students in Year $year"
        )
    }

    /**
     * Auto-enable users whose disabledUntil has passed
     * Called by scheduled job
     */
    @Transactional
    fun autoEnableExpiredUsers(): Int {
        val now = LocalDateTime.now()

        // Find users who should be re-enabled
        val usersToEnable = userRepository.findAllStudents()
            .filter { student ->
                !student.isEnabled &&
                        student.disabledUntil != null &&
                        student.disabledUntil!! <= now
            }

        if (usersToEnable.isEmpty()) {
            return 0
        }

        // Re-enable users
        usersToEnable.forEach { student ->
            student.isEnabled = true
            student.disabledUntil = null
            student.disableReason = null
            student.attendance = true  // Re-enable attendance
        }

        userRepository.saveAll(usersToEnable)

        // Send notifications
        usersToEnable.forEach { student ->
            try {
                if (student.fcmToken != null) {
                    fcmService.sendDataNotification(
                        targetUserId = student.id,
                        data = mapOf(
                            "action" to "ACCOUNT_ENABLED",
                            "isEnabled" to "true",
                            "disabledUntil" to "",
                            "reason" to ""
                        )
                    )

                    fcmService.sendNotification(
                        targetUserId = student.id,
                        title = "Account Enabled",
                        body = "Your account has been automatically re-enabled"
                    )
                }
            } catch (e: Exception) {
                println("Failed to send notification to ${student.id}: ${e.message}")
            }
        }

        return usersToEnable.size
    }
}
