package com.barath.common.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * DTOs for Admin/Class Representative user management operations
 */

/**
 * Request to add a skeleton user (only regno provided, rest inherited from HEAD)
 */
@Serializable
data class AddSkeletonUserRequest(
    val regno: String
)

/**
 * Request to add a single student with full details
 */
@Serializable
data class AddSingleStudentRequest(
    val regno: String,
    val name: String,
    val dept: String,
    val year: Int,
    val gender: String
)

/**
 * Student information for class management
 */
@Serializable
data class ManagedStudentDTO(
    val id: String,           // Regno
    val name: String,
    @SerialName("profileComplete")
    val isProfileComplete: Boolean,
    val year: Int,
    val dept: String,
    val gender: String,
    @SerialName("admin_level")
    val adminLevel: String? = "NONE",
    @SerialName("enabled")
    val isEnabled: Boolean = true
)

/**
 * Response containing list of students managed by a HEAD
 */
@Serializable
data class ManagedStudentsResponse(
    val students: List<ManagedStudentDTO>,
    val classInfo: String    // e.g., "CSE - 3rd Year - Male"
)

/**
 * Request to complete user profile (first login name entry)
 */
@Serializable
data class CompleteProfileRequest(
    val userId: String,
    val name: String
)

/**
 * Request to promote students to next academic year
 * Security: Only HEAD can use this
 */
@Serializable
data class PromoteYearRequest(
    val headId: String,
    val fromYear: Int,
    val toYear: Int,
    val dept: String? = null  // null = all departments the HEAD can manage
)

/**
 * Request for bulk delete operations
 * Security: Only HEAD can use this
 */
@Serializable
data class BulkDeleteRequest(
    val headId: String,
    val year: Int? = null,
    val dept: String? = null,
    val regnos: List<String>? = null  // For deleting specific students
)

/**
 * Response containing student counts grouped by year
 */
@Serializable
data class YearCountDTO(
    val year: Int,
    val count: Int
)

@Serializable
data class StudentCountResponse(
    val counts: List<YearCountDTO>,
    val totalCount: Int,
    val scope: String  // Description like "CSE - Male" or "All Departments - Male"
)

/**
 * Request to delete final year students (year 4)
 * Requires confirmation string "DELETE YEAR 4"
 */
@Serializable
data class DeleteFinalYearRequest(
    val headId: String,
    val dept: String? = null, // null = all departments the HEAD can manage
    val confirmation: String // Must match "DELETE YEAR 4"
)

/**
 * Request to perform cascade promotion (Delete 4, 3->4, 2->3, 1->2)
 */
@Serializable
data class CascadePromoteRequest(
    val headId: String,
    val dept: String? = null,
    val confirmation: String // Must match "DELETE YEAR 4"
)

/**
 * Request to transfer admin access from current HEAD to target user
 */
@Serializable
data class TransferAdminAccessRequest(
    val currentHeadId: String,
    val targetUserId: String,
    val confirmation: String  // Must be "TRANSFER ADMIN ACCESS"
)

/**
 * Extended student info for admin editing screen
 */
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
    val weeklyFoodCount: Int, // Total count of weekly meals
    val hasConfirmedToday: Boolean,
    val lastLoginTime: String?, // ISO datetime
    val adminLevel: String,
    val isEnabled: Boolean = true,
    val disabledUntil: String? = null,
    val disableReason: String? = null
)

/**
 * Request to update student fields via admin
 */
@Serializable
data class AdminEditRequest(
    val targetUserId: String,
    val field: EditField,
    val attendance: Boolean? = null,
    val weeklyPlan: com.barath.common.dto.WeeklyDietPlanRequest? = null,
    val nextDayMeals: com.barath.common.dto.DailyStatusRequest? = null
)

@Serializable
enum class EditField {
    ATTENDANCE,
    WEEKLY_PLAN,
    NEXT_DAY_MEALS
}

/**
 * Admin log entry for student profile display
 */
@Serializable
data class AdminLogEntryDTO(
    val id: Long,
    val message: String,
    val timestamp: String,
    val canClear: Boolean = true
)

