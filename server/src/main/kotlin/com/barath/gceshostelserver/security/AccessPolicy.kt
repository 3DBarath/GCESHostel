package com.barath.gceshostelserver.security

import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.data.entity.UserEntity

/**
 * Who may change student membership and administrative roles.
 *
 * Admission, removal, deactivation, promotion, student details and
 * billing-related corrections change who is billed and for what, so they belong to the
 * hostel office in GCES Office (STAFF_ADMIN) and the developer administrator (DEV_ADMIN).
 * Student roles (Mess Committee, Dept. Rep, Hostel Rep) never grant them; student-role
 * assignment itself follows the scoped rules in RoleManagementService.
 */
object AccessPolicy {

    val OFFICE_ROLES = setOf("STAFF_ADMIN", "DEV_ADMIN")

    /** Roles a student account can hold. DEV_ADMIN is given only by a DEV_ADMIN. */
    val STUDENT_ROLES = listOf("NONE", "NORMAL", "HEAD_DEPT", "HEAD")

    /** Staff roles the office can give. STAFF_ADMIN is given only by a DEV_ADMIN. */
    val STAFF_ROLES = listOf("STAFF_WARDEN", "STAFF_MESS", "STAFF_MAINTENANCE", "STAFF_ELECTRICIAN", "STAFF_NORMAL")

    fun isOffice(user: UserEntity?): Boolean = user != null && user.isEnabled && user.role in OFFICE_ROLES

    /** Refuses anyone but the hostel office; [action] completes "Only the hostel office can ...". */
    fun requireOffice(user: UserEntity, action: String) {
        if (!isOffice(user)) throw PermissionDeniedException("Only the hostel office can $action. Use GCES Office.")
    }

    /**
     * A staff role as stored. Older GCES Office pages sent the misspelt STAFF_ELECTRITION;
     * it is stored as STAFF_ELECTRICIAN. Anything that is not a staff role is refused, so a
     * staff account can never be given a student role such as HEAD or HEAD_DEPT.
     */
    fun staffRole(raw: String?, actor: UserEntity): String {
        val role = raw?.trim()?.uppercase().orEmpty().let { if (it == "STAFF_ELECTRITION") "STAFF_ELECTRICIAN" else it }
        if (role == "STAFF_ADMIN") {
            if (actor.role != "DEV_ADMIN") throw PermissionDeniedException("Only the developer administrator can give the Office administrator role.")
            return role
        }
        if (role !in STAFF_ROLES) throw ValidationException("Choose a staff role: ${STAFF_ROLES.joinToString()}${if (actor.role == "DEV_ADMIN") ", STAFF_ADMIN" else ""}.")
        return role
    }
}
