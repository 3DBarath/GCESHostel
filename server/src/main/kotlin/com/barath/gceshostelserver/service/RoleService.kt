package com.barath.gceshostelserver.service

import com.barath.common.data.AdminLevel
import com.barath.gceshostelserver.data.entity.AdminAuditLog
import com.barath.gceshostelserver.repository.AdminAuditRepository
import com.barath.gceshostelserver.repository.UserRepository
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
        // 1. Zero Trust: Fetch Requester from DB
        val requester = userRepository.getStudentOrThrow(requesterId)
        val requesterRole = try {
            AdminLevel.valueOf(requester.admin_level)
        } catch (e: Exception) {
            AdminLevel.NONE
        }

        // 2. Hierarchy Rule: Only HEAD can write
        if (requesterRole != AdminLevel.HEAD) {
            throw SecurityException("Only HEAD admins can promote/demote users.")
        }

        // 3. Suicide Prevention: Cannot change own role
        if (requester.id == targetUserId) {
            throw IllegalArgumentException("You cannot change your own role. Transfer power first if needed.")
        }

        val target = userRepository.getStudentOrThrow(targetUserId)
        val oldRoleStr = target.admin_level
        val oldRole = try { AdminLevel.valueOf(oldRoleStr) } catch(e: Exception) { AdminLevel.NONE }

        // 4. Coup Prevention: HEAD cannot be demoted by another (unless implemented carefully, but for now strict blocking per prompt "A HEAD admin cannot be demoted by anyone else")
        // The prompt says: "A HEAD admin cannot be demoted by anyone else (unless multiple HEADs exist, but even then, prompt for caution)."
        // For strict safety without complex UI confirmation flow in backend, let's allow it only if they are NOT the same user (already checked) 
        // AND we might want to count HEADs? For now, I'll allow HEAD to demote another HEAD if needed, BUT prompt said "Coup Prevention".
        // Let's assume for this "Fort Knox" pass, we BLOCK it to be safe, or allow it.
        // Re-reading strict rules: "A HEAD admin cannot be demoted by anyone else"
        if (oldRole == AdminLevel.HEAD) {
             throw SecurityException("A HEAD admin cannot be demoted by another administrator. Please contact system maintenance.")
        }

        // 5. Execute Update
        target.admin_level = newRole.name
        userRepository.save(target)

        // 6. Audit or Die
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
