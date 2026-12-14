package com.barath.gceshostelserver.service

import com.barath.common.dto.AddStaffRequest
import com.barath.common.dto.ManagedStaffsResponse
import com.barath.common.dto.UpdateStaffRequest
import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.data.entity.AdminAuditLog
import com.barath.gceshostelserver.data.entity.StaffEntity
import com.barath.gceshostelserver.security.JwtAuthenticationFilter
import com.barath.gceshostelserver.repository.AdminAuditLogRepository
import com.barath.gceshostelserver.repository.RefreshTokenRepository
import com.barath.gceshostelserver.repository.SessionRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.getOrThrow
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class StaffManagementService(
    private val userRepository: UserRepository,
    private val passwordEncoder: PasswordEncoder,
    private val staffAppAccessService: StaffAppAccessService,
    private val sessionRepository: SessionRepository,
    private val refreshTokenRepository: RefreshTokenRepository,
    private val jwtAuthenticationFilter: JwtAuthenticationFilter,
    private val auditLogRepository: AdminAuditLogRepository
) {

    private val emailPattern = Regex("^[^\\s@]+@[^\\s@]+\\.[A-Za-z0-9-]{2,}$")

    /** Returns the cleaned email, or null to clear it. Rejects invalid or duplicate addresses. */
    private fun cleanEmail(raw: String?, ownerId: String): String? {
        val email = raw?.trim()?.lowercase()
        if (email.isNullOrEmpty()) return null
        if (!emailPattern.matches(email)) {
            throw ValidationException("Enter a valid email address")
        }
        val holder = userRepository.findByEmail(email).orElse(null)
        if (holder != null && holder.id != ownerId) {
            throw ValidationException("Email $email is already used by another account")
        }
        return email
    }

    @Transactional(readOnly = true)
    fun getStaffs(adminId: String): ManagedStaffsResponse {
        val admin = userRepository.getOrThrow(adminId, "User")
        val role = admin.role ?: "NONE"

        if (role != "STAFF_ADMIN" && role != "DEV_ADMIN") {
            throw PermissionDeniedException("Only STAFF_ADMIN can view staff members")
        }

        val rolesByUser = staffAppAccessService.activeRolesByUser()
        val staffs = userRepository.findManagedStaffDTOs()
            .filter { it.id != adminId }
            .map { it.copy(appRoles = rolesByUser[it.id] ?: emptyList()) }
        return ManagedStaffsResponse(staffs = staffs)
    }

    @Transactional
    fun addStaff(adminId: String, request: AddStaffRequest): String {
        val admin = userRepository.getOrThrow(adminId, "User")
        val role = admin.role ?: "NONE"

        if (role != "STAFF_ADMIN" && role != "DEV_ADMIN") {
            throw PermissionDeniedException("Only STAFF_ADMIN can add staff members")
        }

        if (request.id.isBlank() || request.name.isBlank() || request.role.isBlank()) {
            throw ValidationException("Staff ID, Name, and Role are mandatory")
        }

        // Only staff roles; STAFF_ADMIN only from the developer administrator.
        val staffRole = com.barath.gceshostelserver.security.AccessPolicy.staffRole(request.role, admin)

        if (userRepository.existsById(request.id)) {
            throw ValidationException("User with ID ${request.id} already exists")
        }

        val email = cleanEmail(request.email, request.id)
        // Validate application access before anything is written.
        val appRoles = staffAppAccessService.validate(request.appRoles ?: emptyList())

        val staff = StaffEntity(
            id = request.id,
            name = request.name,
            password = passwordEncoder.encode(request.id),
            role = staffRole,
            gender = request.gender,
            department = request.department,
            phoneNumber = request.phoneNumber,
            isProfileComplete = false
        )
        staff.email = email

        userRepository.saveAndFlush(staff)
        if (appRoles.isNotEmpty()) {
            staffAppAccessService.replaceRoles(adminId, staff.id, appRoles)
        }
        return "Staff ${request.name} (${request.id}) added successfully."
    }

    @Transactional
    fun updateStaff(adminId: String, request: UpdateStaffRequest): String {
        val admin = userRepository.getOrThrow(adminId, "User")
        val adminRole = admin.role ?: "NONE"

        if (adminRole != "STAFF_ADMIN" && adminRole != "DEV_ADMIN") {
            throw PermissionDeniedException("Only STAFF_ADMIN can update staff members")
        }

        val targetUser = userRepository.getOrThrow(request.targetId, "Staff")
        if (targetUser !is StaffEntity) {
            throw ValidationException("Target user is not a staff member")
        }

        val restrictedRoles = setOf("STAFF_ADMIN", "HEAD", "DEV_ADMIN")
        if (targetUser.role in restrictedRoles && targetUser.id != admin.id && adminRole != "DEV_ADMIN") {
            throw PermissionDeniedException("Cannot modify ${targetUser.role} staff members")
        }

        // A changed role must be a staff role (STAFF_ADMIN only from the developer administrator).
        val newRole = request.role?.takeIf { it.trim().uppercase() != targetUser.role }?.let { com.barath.gceshostelserver.security.AccessPolicy.staffRole(it, admin) }
        if (newRole != null && targetUser.role == "DEV_ADMIN") {
            throw PermissionDeniedException("The developer administrator's role cannot be changed here.")
        }

        val newName = request.name?.trim()
        if (request.name != null && newName.isNullOrEmpty()) {
            throw ValidationException("Name cannot be empty")
        }
        val emailChange = request.email?.let { cleanEmail(it, targetUser.id) to true }
        val appRoles = request.appRoles?.let { staffAppAccessService.validate(it) }

        val previousRole = targetUser.role
        newName?.let { targetUser.name = it }
        newRole?.let { targetUser.role = it }
        request.gender?.let { targetUser.gender = it }
        request.department?.let { targetUser.department = it }
        request.phoneNumber?.let { targetUser.phoneNumber = it }
        if (emailChange != null) targetUser.email = emailChange.first

        userRepository.save(targetUser)
        if (targetUser.role != previousRole) {
            auditLogRepository.save(
                AdminAuditLog(
                    actorId = adminId, targetId = targetUser.id, actionType = "ROLE_CHANGE",
                    previousValue = previousRole, newValue = targetUser.role, ipAddress = null
                )
            )
            // The new role applies from the next request, not when the cached role expires.
            jwtAuthenticationFilter.invalidateUserRoleCache(targetUser.id)
        }
        if (appRoles != null) {
            staffAppAccessService.replaceRoles(adminId, targetUser.id, appRoles)
        }
        return "Staff details for ${targetUser.name} updated successfully."
    }

    @Transactional
    fun removeStaff(adminId: String, targetId: String): String {
        val admin = userRepository.getOrThrow(adminId, "User")
        val adminRole = admin.role ?: "NONE"

        if (adminRole != "STAFF_ADMIN" && adminRole != "DEV_ADMIN") {
            throw PermissionDeniedException("Only STAFF_ADMIN can remove staff members")
        }

        val targetUser = userRepository.getOrThrow(targetId, "Staff")
        if (targetUser !is StaffEntity) {
            throw ValidationException("Target user is not a staff member")
        }

        if (targetUser.role == "HEAD" || targetUser.role == "DEV_ADMIN") {
            throw PermissionDeniedException("Cannot remove HEAD or DEV_ADMIN staff")
        }

        userRepository.delete(targetUser)
        return "Staff ${targetUser.name} removed successfully."
    }

    @Transactional
    fun resetStaffPasswordToDefault(adminId: String, staffId: String): String {
        val admin = userRepository.getOrThrow(adminId, "User")
        val adminRole = admin.role ?: "NONE"

        if (adminRole != "STAFF_ADMIN" && adminRole != "DEV_ADMIN") {
            throw PermissionDeniedException("Only STAFF_ADMIN can reset staff passwords")
        }

        val targetUser = userRepository.getOrThrow(staffId, "Staff")
        if (targetUser !is StaffEntity) {
            throw ValidationException("Target user is not a staff member")
        }

        val restrictedRoles = setOf("HEAD", "DEV_ADMIN")
        if (targetUser.role in restrictedRoles && adminRole != "DEV_ADMIN") {
            throw PermissionDeniedException("Cannot reset password for ${targetUser.role} staff members")
        }

        targetUser.password = passwordEncoder.encode(targetUser.id)
        targetUser.isProfileComplete = false
        userRepository.save(targetUser)

        // A reset (often for a lost or compromised account) ends every existing sign-in, as a self-service reset does.
        sessionRepository.findByUserIdAndIsActive(targetUser.id, true).forEach { s ->
            s.sessionId?.let { jwtAuthenticationFilter.invalidateSessionCache(it) }
        }
        refreshTokenRepository.deleteByUserId(targetUser.id)
        sessionRepository.invalidateAllUserSessions(targetUser.id)
        return "Password for ${targetUser.name} (${targetUser.id}) has been reset to default."
    }
}
