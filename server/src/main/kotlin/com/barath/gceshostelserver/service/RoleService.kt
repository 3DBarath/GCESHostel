package com.barath.gceshostelserver.service

import com.barath.common.data.AdminLevel
import com.barath.gceshostelserver.data.entity.AdminAuditLog
import com.barath.gceshostelserver.repository.AdminAuditRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.getOrThrow
import com.barath.gceshostelserver.repository.getStudentOrThrow
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class RoleService(
    private val userRepository: UserRepository,
    private val auditRepository: AdminAuditRepository
) {

    @Transactional
    fun changeUserRole(requesterId: String, targetUserId: String, newRole: AdminLevel, ipAddress: String?) {
        val requester = userRepository.getOrThrow(requesterId, "User")
        val requesterRole = requester.role ?: "NONE"

        if (requesterRole != "DEV_ADMIN" && requesterRole != "HEAD" && requesterRole != "HEAD_DEPT" && !requesterRole.startsWith("STAFF")) {
            throw SecurityException("Only authorized administrators can promote/demote users.")
        }

        if (requester.id == targetUserId) {
            throw IllegalArgumentException("You cannot change your own role. Transfer power first if needed.")
        }

        val target = userRepository.getStudentOrThrow(targetUserId)
        val oldRoleStr = target.admin_level
        val oldRole = try {
            AdminLevel.valueOf(oldRoleStr)
        } catch (e: Exception) {
            AdminLevel.NONE
        }

        if (oldRole == AdminLevel.HEAD) {
            throw SecurityException("A HEAD admin cannot be demoted by another administrator. Please contact system maintenance.")
        }

        target.admin_level = newRole.name
        userRepository.save(target)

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
