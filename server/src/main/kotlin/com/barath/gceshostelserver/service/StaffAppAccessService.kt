package com.barath.gceshostelserver.service

import com.barath.common.dto.StaffAppRoleDTO
import com.barath.gceshostelserver.data.entity.AdminAuditLog
import com.barath.gceshostelserver.data.entity.StaffAppRoleEntity
import com.barath.gceshostelserver.repository.AdminAuditLogRepository
import com.barath.gceshostelserver.repository.DepartmentRepository
import com.barath.gceshostelserver.repository.StaffAppRoleRepository
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.OffsetDateTime

/**
 * Reads and changes a staff member's responsibilities in the other hostel
 * applications. Callers are responsible for permission checks.
 */
@Service
class StaffAppAccessService(
    private val staffAppRoleRepository: StaffAppRoleRepository,
    private val departmentRepository: DepartmentRepository,
    private val adminAuditLogRepository: AdminAuditLogRepository
) {
    private val log = LoggerFactory.getLogger(StaffAppAccessService::class.java)

    @Transactional(readOnly = true)
    fun activeRolesByUser(): Map<String, List<StaffAppRoleDTO>> =
        staffAppRoleRepository.findByRevokedAtIsNull()
            .groupBy { it.userId }
            .mapValues { (_, rows) -> rows.map { it.toDto() }.sortedWith(DTO_ORDER) }

    @Transactional(readOnly = true)
    fun activeRoles(userId: String): List<StaffAppRoleDTO> =
        staffAppRoleRepository.findByUserIdAndRevokedAtIsNull(userId).map { it.toDto() }.sortedWith(DTO_ORDER)

    /** Validates a requested set without saving it (so a staff create/update can fail before any write). */
    @Transactional(readOnly = true)
    fun validate(requested: List<StaffAppRoleDTO>): List<StaffAppRoleDTO> =
        AppAccessCatalog.normalize(requested, ::resolveDepartment)

    /**
     * Makes [requested] the complete set of active responsibilities of [userId].
     * Existing rows with the same scope are re-activated, missing ones revoked.
     * Returns true if anything changed.
     */
    @Transactional
    fun replaceRoles(actorId: String, userId: String, requested: List<StaffAppRoleDTO>): Boolean {
        val wanted = validate(requested)
        val existing = staffAppRoleRepository.findByUserId(userId)
        val now = OffsetDateTime.now()

        val before = existing.filter { it.isActive }.map { it.toDto() }.sortedWith(DTO_ORDER)
        val wantedKeys = wanted.map { keyOf(userId, it) }.toSet()
        val existingByKey = existing.associateBy { it.scopeKey() }

        // Revoke responsibilities that are no longer wanted.
        for (row in existing) {
            if (row.isActive && row.scopeKey() !in wantedKeys) {
                row.revokedAt = now
                row.revokedBy = actorId
                row.updatedAt = now
                staffAppRoleRepository.save(row)
            }
        }

        // Grant or re-activate wanted responsibilities.
        for (dto in wanted) {
            val row = existingByKey[keyOf(userId, dto)]
            if (row == null) {
                staffAppRoleRepository.save(
                    StaffAppRoleEntity(
                        userId = userId, app = dto.app, role = dto.role,
                        gender = dto.gender, year = dto.year, department = dto.department,
                        grantedBy = actorId, createdAt = now, updatedAt = now
                    )
                )
            } else if (!row.isActive) {
                row.revokedAt = null
                row.revokedBy = null
                row.grantedBy = actorId
                row.updatedAt = now
                staffAppRoleRepository.save(row)
            }
        }

        val after = wanted.sortedWith(DTO_ORDER)
        if (before == after) return false

        adminAuditLogRepository.save(
            AdminAuditLog(
                actorId = actorId,
                targetId = userId,
                actionType = "APP_ACCESS_CHANGE",
                previousValue = describe(before),
                newValue = describe(after)
            )
        )
        log.info("Application access of {} changed by {}: [{}] -> [{}]", userId, actorId, describe(before), describe(after))
        return true
    }

    private fun resolveDepartment(code: String): String? =
        departmentRepository.findAll().firstOrNull { it.code.equals(code.trim(), ignoreCase = true) }?.code

    private fun keyOf(userId: String, dto: StaffAppRoleDTO): String =
        listOf(userId, dto.app, dto.role, dto.gender ?: "", dto.year?.toString() ?: "", dto.department ?: "")
            .joinToString("|")

    private fun StaffAppRoleEntity.toDto() =
        StaffAppRoleDTO(app = app, role = role, gender = gender, year = year, department = department)

    companion object {
        private val DTO_ORDER = compareBy<StaffAppRoleDTO>({ it.app }, { it.role }, { it.gender ?: "" }, { it.year ?: -1 }, { it.department ?: "" })

        fun describe(roles: List<StaffAppRoleDTO>): String =
            if (roles.isEmpty()) "none" else roles.joinToString(", ") { r ->
                buildString {
                    append(r.app).append(':').append(r.role)
                    val scope = listOfNotNull(
                        r.gender,
                        r.department,
                        r.year?.let { if (it == 0) "ALL_YEARS" else "YEAR_$it" }
                    )
                    if (scope.isNotEmpty()) append(scope.joinToString("/", prefix = "(", postfix = ")"))
                }
            }
    }
}
