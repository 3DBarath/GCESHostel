package com.barath.gceshostelserver.service

import com.barath.common.data.AdminLevel
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/**
 * The older role endpoint (/api/admin/roles/update). It follows the same rule as
 * /api/admin/manage/student/role ([RoleManagementService.updateUserRole]): only the
 * hostel office changes student roles, and every change is audited with who made it.
 */
@Service
class RoleService(
    private val roleManagementService: RoleManagementService
) {

    @Transactional
    fun changeUserRole(requesterId: String, targetUserId: String, newRole: AdminLevel, @Suppress("UNUSED_PARAMETER") ipAddress: String?) {
        roleManagementService.updateUserRole(requesterId, targetUserId, newRole.name)
    }
}
