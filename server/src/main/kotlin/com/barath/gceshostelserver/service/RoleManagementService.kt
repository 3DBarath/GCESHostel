package com.barath.gceshostelserver.service

import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.data.entity.AdminAuditLog
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.repository.AdminAuditLogRepository
import com.barath.gceshostelserver.service.FCMService
import com.barath.gceshostelserver.repository.SessionRepository
import com.barath.gceshostelserver.repository.StudentRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.getOrThrow
import com.barath.gceshostelserver.repository.getStudentOrThrow
import com.barath.gceshostelserver.security.JwtAuthenticationFilter
import com.barath.gceshostelserver.util.AfterCommitExecutor
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.slf4j.LoggerFactory

@Service
class RoleManagementService(
    private val userRepository: UserRepository,
    private val fcmService: FCMService,
    private val studentRepository: StudentRepository,
    private val jwtAuthenticationFilter: JwtAuthenticationFilter,
    private val sessionRepository: SessionRepository,
    private val afterCommitExecutor: AfterCommitExecutor,
    private val auditLogRepository: AdminAuditLogRepository
) {
    private val log = LoggerFactory.getLogger(RoleManagementService::class.java)

    @Transactional
    fun updateUserRole(headId: String, targetId: String, newRole: String): String {
        val head = userRepository.getOrThrow(headId, "User")
        val role = head.role ?: "NONE"
        if (!head.isEnabled) throw PermissionDeniedException("Disabled accounts cannot change student roles.")

        val targetUser = userRepository.getStudentOrThrow(targetId)
        if (targetUser.id == head.id) throw ValidationException("You cannot change your own role.")
        if (targetUser.admin_level == "DEV_ADMIN" && role != "DEV_ADMIN") {
            throw PermissionDeniedException("Only the developer administrator can change a developer administrator.")
        }

        val validRoles = if (role == "DEV_ADMIN") com.barath.gceshostelserver.security.AccessPolicy.STUDENT_ROLES + "DEV_ADMIN" else com.barath.gceshostelserver.security.AccessPolicy.STUDENT_ROLES
        if (newRole !in validRoles) {
            throw ValidationException("Choose a student role: ${validRoles.joinToString()}.")
        }
        val actorStudent = head as? StudentEntity
        if (!com.barath.common.data.canChangeStudentRole(
                actorLevel = com.barath.common.data.AdminLevel.fromString(role),
                actorDept = actorStudent?.dept,
                actorYear = actorStudent?.year,
                actorGender = actorStudent?.gender,
                targetCurrentLevel = com.barath.common.data.AdminLevel.fromString(targetUser.admin_level),
                targetDept = targetUser.dept,
                targetYear = targetUser.year,
                targetGender = targetUser.gender,
                newRole = com.barath.common.data.AdminLevel.fromString(newRole)
            )
        ) {
            throw PermissionDeniedException("You cannot change this student's role to $newRole.")
        }
        if (!targetUser.isEnabled && newRole != "NONE") {
            throw ValidationException("Enable the student's account before giving it a role.")
        }

        if (newRole == "HEAD_DEPT") {
            val existingRep = userRepository.findByDeptAndYearAndGenderAndAdminLevel(
                dept = targetUser.dept,
                year = targetUser.year,
                gender = targetUser.gender,
                adminLevel = "HEAD_DEPT"
            )

            if (existingRep != null && existingRep.id != targetUser.id) {
                throw ValidationException("A Class Representative (${existingRep.name}) already exists for ${targetUser.dept} Year ${targetUser.year}")
            }
        }

        val previousRole = targetUser.admin_level
        targetUser.admin_level = newRole
        userRepository.save(targetUser)
        // Role grants decide who can administer the hostel; each one names who made it.
        auditLogRepository.save(
            AdminAuditLog(
                actorId = headId, targetId = targetUser.id, actionType = "ROLE_CHANGE",
                previousValue = previousRole, newValue = newRole, ipAddress = null
            )
        )
        jwtAuthenticationFilter.invalidateUserRoleCache(targetUser.id)
        // A lowered role ends the student's sessions, so the app reloads with the new permissions.
        if (com.barath.common.data.AdminLevel.fromString(newRole).priority < com.barath.common.data.AdminLevel.fromString(previousRole).priority) {
            sessionRepository.findByUserIdAndIsActive(targetUser.id, true).forEach { s ->
                s.sessionId?.let { jwtAuthenticationFilter.invalidateSessionCache(it) }
            }
            sessionRepository.invalidateAllUserSessions(targetUser.id)
        }

        val targetToken = targetUser.fcmToken
        val targetUserId = targetUser.id
        afterCommitExecutor.execute {
            try {
                if (targetToken != null) {
                    fcmService.sendDataNotification(
                        targetUserId = targetUserId,
                        data = mapOf(
                            "action" to "ROLE_UPDATED",
                            "newRole" to newRole
                        )
                    )
                }
            } catch (e: Exception) {
                log.warn("Failed to send role update notification to {}: {}", targetUserId, e.message)
            }
        }

        return "User role updated to $newRole"
    }

    @Transactional
    fun transferAdminAccess(currentHeadId: String, targetUserId: String, confirmation: String): String {
        val currentHead = userRepository.getStudentOrThrow(currentHeadId)
        val role = currentHead.role ?: "NONE"

        // Only a Hostel Rep hands over their own role. It moves the role; it never adds one,
        // and it cannot reach the office or developer roles (the office assigns roles in GCES Office).
        if (role != "HEAD" || !currentHead.isEnabled) {
            throw PermissionDeniedException("Only the Hostel Rep can pass on the Hostel Rep role.")
        }

        if (confirmation != "TRANSFER ADMIN ACCESS") {
            throw ValidationException("Incorrect confirmation text. Please type 'TRANSFER ADMIN ACCESS'")
        }

        if (currentHeadId == targetUserId) {
            throw ValidationException("Cannot transfer admin access to yourself")
        }

        val targetUser = studentRepository.findById(targetUserId).orElse(null)
            ?: throw ValidationException("Target user not found")

        if (targetUser.gender != currentHead.gender) {
            throw ValidationException("Target user is not in the same gender group (${currentHead.gender})")
        }

        if (targetUser.admin_level == "HEAD") {
            throw ValidationException("Target user is already a HEAD. Cannot transfer to existing HEAD.")
        }
        if (targetUser.admin_level !in setOf("NONE", "NORMAL", "HEAD_DEPT")) {
            throw PermissionDeniedException("The Hostel Rep role can only be passed to a student.")
        }
        if (!targetUser.isEnabled) {
            throw ValidationException("The chosen student's account is disabled.")
        }

        currentHead.admin_level = "NONE"
        targetUser.admin_level = "HEAD"

        studentRepository.save(currentHead)
        studentRepository.save(targetUser)
        auditLogRepository.save(
            AdminAuditLog(
                actorId = currentHeadId, targetId = targetUser.id, actionType = "ADMIN_ACCESS_TRANSFER",
                previousValue = "HEAD: $currentHeadId", newValue = "HEAD: ${targetUser.id}", ipAddress = null
            )
        )

        listOf(currentHead.id, targetUser.id).forEach { uid ->
            jwtAuthenticationFilter.invalidateUserRoleCache(uid)
            sessionRepository.findByUserIdAndIsActive(uid, true).forEach { s ->
                s.sessionId?.let { jwtAuthenticationFilter.invalidateSessionCache(it) }
            }
            sessionRepository.invalidateAllUserSessions(uid)
        }

        val notifications = listOf(currentHead, targetUser).mapNotNull { user ->
            if (user.fcmToken == null) null
            else {
                val reason = if (user.id == currentHeadId) {
                    "Admin access transferred to ${targetUser.name ?: targetUser.id}"
                } else {
                    "You have been promoted to HEAD by ${currentHead.name ?: currentHead.id}"
                }
                user.id to reason
            }
        }

        afterCommitExecutor.execute {
            notifications.forEach { (uid, reason) ->
                try {
                    fcmService.sendDataNotification(
                        targetUserId = uid,
                        data = mapOf(
                            "action" to "FORCE_LOGOUT",
                            "reason" to reason
                        )
                    )
                } catch (e: Exception) {
                    log.warn("Failed to send logout notification to {}: {}", uid, e.message)
                }
            }
        }

        return "Admin access transferred successfully from ${currentHead.name.ifEmpty { currentHeadId }} to ${targetUser.name.ifEmpty { targetUserId }}. Both users have been logged out."
    }
}
