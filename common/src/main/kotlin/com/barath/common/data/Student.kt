package com.barath.common.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class StudentType {
    STANDARD, LATERAL, TRANSFER, UNSPECIFIED;

    companion object {
        fun fromString(value: String): StudentType {
            return entries.firstOrNull { it.name == value } ?: UNSPECIFIED
        }
    }
}


val baseStudentPermission = UserPermission(
    announcementCapabilities = AnnouncementCapabilities(canReceive = true),
    complaintCapabilities = ComplaintCapabilities(
        sendLevel = ComplaintType.ALL, receiveLevel = listOf(
            ComplaintType.MISSING_ITEM, ComplaintType.FLOOR
        )
    ),
    reviewCap = ReviewCap(canPost = true, canView = true),
    attendanceCap = AttendanceCap(canPost = true, viewLevel = AttendanceLevel.NONE),
    tokenCap = TokenCap(canPost = true),
    menuPermission = MenuCap(canView = true),
    countPermission = CountCapabilities(canEnter = true),
    userCapabilities = UserCapabilities(canView = true)
)

@com.fasterxml.jackson.annotation.JsonTypeName("student")
@Serializable
@SerialName("student")
data class Student(
    override val id: String,
    override val name: String,
    val dept: String,
    val gender: Gender,
    val year: Int,
    val attendance: Boolean,
    val admin_level: AdminLevel = AdminLevel.NONE,
    val active_tokens: List<String> = emptyList(),
    val permanent_tokens: List<String> = emptyList(),
    val isProfileComplete: Boolean = false,
    val isEnabled: Boolean = true,
    val disabledUntil: String? = null,
    val disableReason: String? = null,
    // Identifier field — 12-digit register number
    val registerNumber: String? = null,
    val studentType: StudentType = StudentType.STANDARD
) : User() {
    override val permission: UserPermission = when (admin_level) {
        AdminLevel.NONE -> baseStudentPermission
        AdminLevel.NORMAL -> baseStudentPermission.copy(
            announcementCapabilities = baseStudentPermission.announcementCapabilities.copy(
                canSend = true,
                sendAccessControl = AnnouncementLevel.ALL
            ),
            tokenCap = baseStudentPermission.tokenCap.copy(canView = true),
            attendanceCap = baseStudentPermission.attendanceCap.copy(viewLevel = AttendanceLevel.FULL)
        )

        AdminLevel.DEV_ADMIN, AdminLevel.HEAD, AdminLevel.HEAD_DEPT -> baseStudentPermission.copy(
            announcementCapabilities = baseStudentPermission.announcementCapabilities.copy(
                canSend = true,
                sendAccessControl = AnnouncementLevel.FULL
            ), tokenCap = baseStudentPermission.tokenCap.copy(
                canView = true,
                canPost = admin_level != AdminLevel.DEV_ADMIN
            ),
            attendanceCap = baseStudentPermission.attendanceCap.copy(viewLevel = AttendanceLevel.FULL),
            menuPermission = baseStudentPermission.menuPermission.copy(
                canEdit = (admin_level == AdminLevel.HEAD && gender != Gender.FEMALE) || admin_level == AdminLevel.DEV_ADMIN
            ),
            countPermission = baseStudentPermission.countPermission.copy(canView = true),
            userCapabilities = baseStudentPermission.userCapabilities.copy(canEdit = true)
        )
    }
}

@Serializable
enum class Gender {
    MALE,
    FEMALE,
    UNSPECIFIED;

    companion object {
        fun fromString(value: String): Gender {
            return entries.firstOrNull { it.name == value } ?: UNSPECIFIED
        }
    }
}

@Serializable
enum class AdminLevel(val priority: Int) {
    DEV_ADMIN(4),
    HEAD(3),
    HEAD_DEPT(2),
    NORMAL(1),
    NONE(0);

    /** Human-readable display name shown throughout the UI. */
    val displayName: String
        get() = when (this) {
            DEV_ADMIN -> "Dev Admin"
            HEAD -> "Hostel Rep"
            HEAD_DEPT -> "Dept. Rep"
            NORMAL -> "Mess Committee"
            NONE -> "Student"
        }

    companion object {
        fun fromString(value: String): AdminLevel {
            return try {
                valueOf(value)
            } catch (e: IllegalArgumentException) {
                NONE
            }
        }
    }
}

fun canChangeStudentRole(
    actorLevel: AdminLevel,
    actorDept: String?,
    actorYear: Int?,
    actorGender: String?,
    targetCurrentLevel: AdminLevel,
    targetDept: String?,
    targetYear: Int?,
    targetGender: String?,
    newRole: AdminLevel
): Boolean {
    val sameHostel = actorGender != null && targetGender != null && actorGender.equals(targetGender, ignoreCase = true)
    val sameClass = sameHostel && actorDept != null && targetDept != null &&
        actorDept.equals(targetDept, ignoreCase = true) && actorYear != null && actorYear == targetYear
    return when (actorLevel) {
        AdminLevel.DEV_ADMIN -> true
        AdminLevel.HEAD -> sameHostel &&
            newRole in setOf(AdminLevel.NONE, AdminLevel.NORMAL, AdminLevel.HEAD_DEPT) &&
            targetCurrentLevel in setOf(AdminLevel.NONE, AdminLevel.NORMAL, AdminLevel.HEAD_DEPT)
        AdminLevel.HEAD_DEPT -> sameClass &&
            newRole in setOf(AdminLevel.NONE, AdminLevel.NORMAL) &&
            targetCurrentLevel in setOf(AdminLevel.NONE, AdminLevel.NORMAL)
        else -> false
    }
}
