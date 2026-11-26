package com.barath.gceshostelserver.service

import com.barath.common.data.AdminLevel
import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.data.entity.AdminAuditLog
import com.barath.gceshostelserver.repository.AdminAuditRepository
import com.barath.gceshostelserver.repository.SessionRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.getOrThrow
import com.barath.gceshostelserver.repository.getStudentOrThrow
import com.barath.gceshostelserver.security.JwtAuthenticationFilter
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class RoleService(
    private val userRepository: UserRepository,
    private val auditRepository: AdminAuditRepository,
    private val jwtAuthenticationFilter: JwtAuthenticationFilter,
    private val sessionRepository: SessionRepository
) {

    @Transactional
    fun changeUserRole(requesterId: String, targetUserId: String, newRole: AdminLevel, ipAddress: String?) {
        val requester = userRepository.getOrThrow(requesterId, "User")
        val requesterRole = requester.role ?: "NONE"

        if (requesterRole != "DEV_ADMIN" && requesterRole != "HEAD" && requesterRole != "HEAD_DEPT") {
            throw PermissionDeniedException("Only authorized administrators can promote/demote users.")
        }

        if (requester.id == targetUserId) {
            throw ValidationException("You cannot change your own role. Transfer power first if needed.")
        }

        val target = userRepository.getStudentOrThrow(targetUserId)
        val oldRoleStr = target.admin_level
        val oldRole = try {
            AdminLevel.valueOf(oldRoleStr)
        } catch (e: Exception) {
            AdminLevel.NONE
        }

        if (oldRole == AdminLevel.HEAD && requesterRole != "DEV_ADMIN") {
            throw SecurityException("A HEAD admin cannot be demoted by another administrator. Please contact system maintenance.")
        }

        if (oldRole == AdminLevel.DEV_ADMIN && requesterRole != "DEV_ADMIN") {
            throw SecurityException("A DEV_ADMIN cannot be demoted by another administrator. Please contact system maintenance.")
        }

        if ((newRole == AdminLevel.DEV_ADMIN || newRole == AdminLevel.HEAD) && requesterRole != "DEV_ADMIN") {
            throw SecurityException("Only DEV_ADMIN can promote users to HEAD or DEV_ADMIN.")
        }

        val requesterAdminLevel = try {
            AdminLevel.valueOf(requesterRole)
        } catch (e: Exception) {
            AdminLevel.NONE
        }

        if (oldRole.priority >= requesterAdminLevel.priority) {
            throw SecurityException("You cannot modify the role of someone with an equal or higher administrator level.")
        }

        if (requesterAdminLevel == AdminLevel.HEAD_DEPT && newRole != AdminLevel.NONE && newRole != AdminLevel.NORMAL) {
            throw SecurityException("A Department Representative can only assign Student (NONE) or Mess Committee (NORMAL) roles.")
        }

        target.admin_level = newRole.name
        userRepository.save(target)
        jwtAuthenticationFilter.invalidateUserRoleCache(target.id)
        if (newRole.priority < oldRole.priority) {
            sessionRepository.findByUserIdAndIsActive(target.id, true).forEach { s ->
                s.sessionId?.let { jwtAuthenticationFilter.invalidateSessionCache(it) }
            }
            sessionRepository.invalidateAllUserSessions(target.id)
        }

        val auditLog = AdminAuditLog(
            actorId = requester.id,
            targetId = target.id,
            actionType = "ROLE_CHANGE",
            previousValue = oldRoleStr,
            newValue = newRole.name,
            ipAddress = ipAddress
        )
        auditRepository.save(auditLog)
    }
}
