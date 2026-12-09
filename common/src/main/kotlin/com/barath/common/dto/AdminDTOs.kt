package com.barath.common.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Positive
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable


@Serializable
data class AddSkeletonUserRequest(
    @field:NotBlank
    val regno: String
)


@Serializable
data class AddSingleStudentRequest(
    @field:NotBlank
    @SerialName("id")
    val regno: String,
    val name: String? = null,
    @field:NotBlank
    val dept: String,
    @field:Positive
    val year: Int,
    @field:NotBlank
    val gender: String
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
data class BulkDeleteRequest(
    val headId: String,
    val year: Int? = null,
    val dept: String? = null,
    val regnos: List<String>? = null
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
    val confirmation: String
)


@Serializable
data class CascadePromoteRequest(
    val headId: String,
    val dept: String? = null,
    val confirmation: String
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
    val outpassRole: String? = null,
    val outpassYear: Int? = null
)

@Serializable
data class ManagedStaffsResponse(
    val staffs: List<ManagedStaffDTO>
)

@Serializable
data class AddStaffRequest(
    val id: String,
    val name: String,
    val role: String,
    val gender: String? = null,
    val department: String? = null,
    val phoneNumber: String? = null,
    val outpassRole: String? = null,
    val outpassYear: Int? = null
)

@Serializable
data class UpdateStaffRequest(
    val targetId: String,
    val role: String? = null,
    val gender: String? = null,
    val department: String? = null,
    val phoneNumber: String? = null,
    val outpassRole: String? = null,
    val outpassYear: Int? = null,
    val clearOutpassRole: Boolean = false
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

