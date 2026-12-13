package com.barath.common.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Positive
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable


@Serializable
data class AddSkeletonUserRequest @JvmOverloads constructor(
    @field:NotBlank
    val regno: String,
    /** Hostel admission (optional): NEW, LATERAL, TRANSFER, REJOIN or OTHER. */
    val admissionCategory: String? = null,
    /** First day in the hostel, YYYY-MM-DD (optional; billing asks for it when missing). */
    val joinedOn: String? = null,
    val admissionNote: String? = null
)


@Serializable
data class AddSingleStudentRequest @JvmOverloads constructor(
    @field:NotBlank
    @SerialName("id")
    val regno: String,
    val name: String? = null,
    @field:NotBlank
    val dept: String,
    @field:Positive
    val year: Int,
    @field:NotBlank
    val gender: String,
    /** Hostel admission (optional): NEW, LATERAL, TRANSFER, REJOIN or OTHER. */
    val admissionCategory: String? = null,
    /** First day in the hostel, YYYY-MM-DD (optional; billing asks for it when missing). */
    val joinedOn: String? = null,
    val admissionNote: String? = null
)


@Serializable
data class ManagedStudentDTO(
    val id: String,
    val name: String,
    @SerialName("profileComplete")
    val isProfileComplete: Boolean,
    val year: Int,
    val dept: String,
    val gender: String,
    @SerialName("admin_level")
    val adminLevel: String? = "NONE",
    @SerialName("enabled")
    val isEnabled: Boolean = true,
    val attendance: Boolean,
    val isVerified: Boolean = false,
    val registerNumber: String? = null,
    val email: String? = null
)


@Serializable
data class ManagedStudentsResponse(
    val students: List<ManagedStudentDTO>,
    val classInfo: String,
    val totalCount: Int? = null,
    val isTruncated: Boolean = false
)


@Serializable
data class CompleteProfileRequest(
    val userId: String,
    val name: String
)


@Serializable
data class PromoteYearRequest(
    val headId: String,
    val fromYear: Int,
    val toYear: Int,
    val dept: String? = null
)


@Serializable
data class BulkDeleteRequest @JvmOverloads constructor(
    val headId: String,
    val year: Int? = null,
    val dept: String? = null,
    val regnos: List<String>? = null,
    /** Why the students left (optional): VACATED, TRANSFERRED, DISCONTINUED, GRADUATED or OTHER. */
    val exitReason: String? = null,
    /** Last day in the hostel, YYYY-MM-DD (optional; billing asks for it when missing). */
    val lastDay: String? = null,
    val exitNote: String? = null
)


@Serializable
data class YearCountDTO(
    val year: Int,
    val count: Int
)

@Serializable
data class StudentCountResponse(
    val counts: List<YearCountDTO>,
    val totalCount: Int,
    val scope: String
)


@Serializable
data class DeleteFinalYearRequest(
    val headId: String,
    val dept: String? = null,
    val confirmation: String,
    /** The graduates' last day in the hostel, YYYY-MM-DD (optional; billing asks for it when missing). */
    val lastDay: String? = null,
    /** MALE (boys hostel), FEMALE (girls hostel) or null for both hostels. */
    val gender: String? = null
)


@Serializable
data class CascadePromoteRequest(
    val headId: String,
    val dept: String? = null,
    val confirmation: String,
    /** Name of the new academic period, for example "2027-28". Optional; the office can rename it. */
    val academicYear: String? = null,
    /** The graduates' last day in the hostel, YYYY-MM-DD (optional; billing asks for it when missing). */
    val lastDay: String? = null,
    /** MALE (boys hostel), FEMALE (girls hostel) or null for both hostels. */
    val gender: String? = null
)


@Serializable
data class TransferAdminAccessRequest(
    val currentHeadId: String,
    val targetUserId: String,
    val confirmation: String
)


@Serializable
data class StudentDetailsDTO(
    val id: String,
    val name: String,
    val year: Int,
    val dept: String,
    val gender: String,
    val attendance: Boolean,
    val next_day_bf: Boolean,
    val next_day_ln: Boolean,
    val next_day_dn: Boolean,
    val weeklyFoodCount: Int,
    val hasConfirmedToday: Boolean,
    val lastLoginTime: String?,
    val adminLevel: String,
    val isEnabled: Boolean = true,
    val disabledUntil: String? = null,
    val disableReason: String? = null,
    val planLabel: String? = null,
    val planDate: String? = null,
    val weeklyPlan: WeeklyDietPlanRequest? = null,
    val active_tokens: List<String> = emptyList(),
    val permanent_tokens: List<String> = emptyList(),
    val registerNumber: String? = null
)


@Serializable
data class AdminEditRequest(
    val targetUserId: String,
    val field: EditField,
    val attendance: Boolean? = null,
    val weeklyPlan: WeeklyDietPlanRequest? = null,
    val nextDayMeals: DailyStatusRequest? = null
)

@Serializable
enum class EditField {
    ATTENDANCE,
    WEEKLY_PLAN,
    NEXT_DAY_MEALS
}

@Serializable
data class ManagedStaffDTO(
    val id: String,
    val name: String,
    val role: String,
    val gender: String?,
    val department: String?,
    val phoneNumber: String?,
    @SerialName("enabled")
    val isEnabled: Boolean = true,
    val email: String? = null,
    val profileComplete: Boolean = true,
    /** Active responsibilities in the other hostel applications (Outpass, MessReduction). */
    val appRoles: List<StaffAppRoleDTO> = emptyList()
) {
    /** Used by the JPQL constructor query; app roles are attached afterwards. */
    constructor(
        id: String,
        name: String,
        role: String,
        gender: String?,
        department: String?,
        phoneNumber: String?,
        isEnabled: Boolean,
        email: String?,
        profileComplete: Boolean
    ) : this(id, name, role, gender, department, phoneNumber, isEnabled, email, profileComplete, emptyList())

    /** Legacy constructor kept for existing callers. */
    constructor(
        id: String,
        name: String,
        role: String,
        gender: String?,
        department: String?,
        phoneNumber: String?,
        isEnabled: Boolean
    ) : this(id, name, role, gender, department, phoneNumber, isEnabled, null, true, emptyList())
}

@Serializable
data class ManagedStaffsResponse(
    val staffs: List<ManagedStaffDTO>
)

/**
 * One responsibility of a staff member in another hostel application.
 *
 * app:  OUTPASS | MESS_REDUCTION
 * role: see [AppAccessCatalogDTO] for the roles of each app and which scope fields they use.
 * gender: MALE | FEMALE (hostel the responsibility covers), when the role is gender scoped.
 * year: 1..4, or 0 for "all years" where the role allows it.
 * department: department code, when the role is department scoped.
 */
@Serializable
data class StaffAppRoleDTO(
    val app: String,
    val role: String,
    val gender: String? = null,
    val year: Int? = null,
    val department: String? = null
)

@Serializable
data class AddStaffRequest(
    val id: String,
    val name: String,
    val role: String,
    val gender: String? = null,
    val department: String? = null,
    val phoneNumber: String? = null,
    val email: String? = null,
    /** Null or empty: no access to the other applications. */
    val appRoles: List<StaffAppRoleDTO>? = null
)

@Serializable
data class UpdateStaffRequest(
    val targetId: String,
    val role: String? = null,
    val gender: String? = null,
    val department: String? = null,
    val phoneNumber: String? = null,
    val name: String? = null,
    /** Null: unchanged. Blank string: clear the email. */
    val email: String? = null,
    /** Null: unchanged. Empty list: revoke all application access. Otherwise the complete new set. */
    val appRoles: List<StaffAppRoleDTO>? = null
)

/** Describes the roles each application supports and the scope fields each role needs (drives the GCESOffice UI). */
@Serializable
data class AppAccessCatalogDTO(
    val apps: List<AppDefinitionDTO>
)

@Serializable
data class AppDefinitionDTO(
    val app: String,
    val label: String,
    val description: String,
    val roles: List<AppRoleDefinitionDTO>
)

@Serializable
data class AppRoleDefinitionDTO(
    val role: String,
    val label: String,
    val description: String,
    /** REQUIRED | NONE */
    val gender: String,
    /** REQUIRED | NONE */
    val department: String,
    /** REQUIRED | NONE */
    val year: String,
    /** Allowed year values when year is REQUIRED (0 = all years). */
    val years: List<Int> = emptyList(),
    /** True if a person may hold this role several times with different scopes. */
    val multipleScopes: Boolean = false
)


@Serializable
data class AdminLogEntryDTO(
    val id: Long,
    val message: String,
    val timestamp: String,
    val canClear: Boolean = true
)

@Serializable
data class RegisterNumberMapping(
    val identifier: String,
    val registerNo: String
)

@Serializable
data class BulkRegisterNumberUpdateRequest(
    val mappings: List<RegisterNumberMapping>
)

