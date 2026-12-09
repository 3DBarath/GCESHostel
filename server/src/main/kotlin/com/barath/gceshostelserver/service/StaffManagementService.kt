package com.barath.gceshostelserver.service

import com.barath.common.dto.AddStaffRequest
import com.barath.common.dto.ManagedStaffsResponse
import com.barath.common.dto.UpdateStaffRequest
import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.data.entity.AdminAuditLog
import com.barath.gceshostelserver.data.entity.OutpassRole
import com.barath.gceshostelserver.data.entity.StaffEntity
import com.barath.gceshostelserver.repository.AdminAuditLogRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.getOrThrow
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class StaffManagementService(
    private val userRepository: UserRepository,
    private val passwordEncoder: PasswordEncoder,
    private val auditLogRepository: AdminAuditLogRepository
) {

    @Transactional(readOnly = true)
    fun getStaffs(adminId: String): ManagedStaffsResponse {
        val admin = userRepository.getOrThrow(adminId, "User")
        val role = admin.role ?: "NONE"

        if (role != "STAFF_ADMIN" && role != "DEV_ADMIN") {
            throw PermissionDeniedException("Only STAFF_ADMIN can view staff members")
        }

        val staffs = userRepository.findManagedStaffDTOs().filter { it.id != adminId }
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

        val restrictedRoles = setOf("STAFF_ADMIN", "HEAD", "DEV_ADMIN")
        if (request.role in restrictedRoles && role != "DEV_ADMIN") {
            throw PermissionDeniedException("Creating staff with role ${request.role} is restricted to DEV_ADMIN.")
        }

        if (userRepository.existsById(request.id)) {
            throw ValidationException("User with ID ${request.id} already exists")
        }

        val parsedOutpassRole = parseOutpassRole(request.outpassRole)
        val normalizedOutpassYear = validateAndNormalizeOutpassScope(
            outpassRole = parsedOutpassRole,
            outpassYear = request.outpassYear,
            department = request.department
        )

        val staff = StaffEntity(
            id = request.id,
            name = request.name,
            password = passwordEncoder.encode(request.id),
            role = request.role,
            gender = request.gender,
            department = request.department,
            phoneNumber = request.phoneNumber,
            isProfileComplete = false,
            outpassRole = parsedOutpassRole,
            outpassYear = normalizedOutpassYear
        )

        userRepository.save(staff)
        if (parsedOutpassRole != null) {
            auditLogRepository.save(
                AdminAuditLog(
                    actorId = adminId,
                    targetId = staff.id,
                    actionType = "OUTPASS_ROLE_CHANGE",
                    previousValue = null,
                    newValue = "${parsedOutpassRole.name}:${normalizedOutpassYear ?: "null"}"
                )
            )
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

        if (request.role != null && request.role in restrictedRoles && targetUser.role != request.role && adminRole != "DEV_ADMIN") {
            throw PermissionDeniedException("Promoting staff to ${request.role} is restricted to DEV_ADMIN.")
        }

        request.role?.let { targetUser.role = it }
        request.gender?.let { targetUser.gender = it }
        request.department?.let { targetUser.department = it }
        request.phoneNumber?.let { targetUser.phoneNumber = it }

        val isOutpassChange = request.clearOutpassRole || request.outpassRole != null || request.outpassYear != null
        if (isOutpassChange) {
            if (adminRole != "STAFF_ADMIN" && adminRole != "DEV_ADMIN") {
                throw PermissionDeniedException("Only STAFF_ADMIN or DEV_ADMIN can change outpass role or year")
            }
            val newOutpassRole = when {
                request.clearOutpassRole || request.outpassRole == "" -> null
                request.outpassRole != null -> parseOutpassRole(request.outpassRole)
                else -> targetUser.outpassRole
            }
            val rawOutpassYear = when {
                request.clearOutpassRole || request.outpassRole == "" -> null
                request.outpassYear != null -> request.outpassYear
                else -> targetUser.outpassYear
            }
            val normalizedYear = validateAndNormalizeOutpassScope(
                outpassRole = newOutpassRole,
                outpassYear = rawOutpassYear,
                department = targetUser.department
            )
            if (newOutpassRole != targetUser.outpassRole || normalizedYear != targetUser.outpassYear) {
                val prevVal = "${targetUser.outpassRole?.name ?: "null"}:${targetUser.outpassYear ?: "null"}"
                val newVal = "${newOutpassRole?.name ?: "null"}:${normalizedYear ?: "null"}"
                targetUser.outpassRole = newOutpassRole
                targetUser.outpassYear = normalizedYear
                auditLogRepository.save(
                    AdminAuditLog(
                        actorId = adminId,
                        targetId = targetUser.id,
                        actionType = "OUTPASS_ROLE_CHANGE",
                        previousValue = prevVal,
                        newValue = newVal
                    )
                )
            }
        }

        userRepository.save(targetUser)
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
        return "Password for ${targetUser.name} (${targetUser.id}) has been reset to default."
    }

    private fun parseOutpassRole(raw: String?): OutpassRole? {
        if (raw.isNullOrBlank()) return null
        val normalized = raw.trim().uppercase()
        return OutpassRole.entries.find { it.name == normalized }
            ?: throw ValidationException("Invalid outpass role: $raw")
    }

    private fun validateAndNormalizeOutpassScope(
        outpassRole: OutpassRole?,
        outpassYear: Int?,
        department: String?
    ): Int? {
        return when (outpassRole) {
            OutpassRole.FACULTY_ADVISOR -> {
                if (department.isNullOrBlank()) {
                    throw ValidationException("FACULTY_ADVISOR requires a valid department")
                }
                if (outpassYear == null || outpassYear !in 1..4) {
                    throw ValidationException("FACULTY_ADVISOR requires outpassYear between 1 and 4")
                }
                outpassYear
            }
            OutpassRole.WARDEN -> {
                if (outpassYear == null || outpassYear !in 0..4) {
                    throw ValidationException("WARDEN requires outpassYear between 0 and 4")
                }
                outpassYear
            }
            OutpassRole.CONTROLLER, OutpassRole.ADMIN, null -> null
        }
    }
}
