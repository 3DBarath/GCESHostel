package com.barath.common.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable


//@Serializable
//sealed class BaseStudent() : User() {
//    abstract val dept: String
//    abstract val year: Int
//    abstract val gender: Gender
//    abstract val attendance: Boolean
//    abstract val is_egg: Boolean
//    abstract val is_always_egg: Boolean
//    abstract val is_chicken: Boolean
//    abstract val is_always_chicken: Boolean
//
//}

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
    val isProfileComplete: Boolean = false
) : User() {
    override val permission: UserPermission = when (admin_level) {
        AdminLevel.NONE -> baseStudentPermission
        AdminLevel.NORMAL -> baseStudentPermission.copy(
            announcementCapabilities = baseStudentPermission.announcementCapabilities.copy(
                canSend = true,
                sendAccessControl = AnnouncementLevel.ALL
            ),
            attendanceCap = baseStudentPermission.attendanceCap.copy(viewLevel = AttendanceLevel.FULL)
        )

        AdminLevel.HEAD, AdminLevel.HEAD_DEPT -> baseStudentPermission.copy(
            announcementCapabilities = baseStudentPermission.announcementCapabilities.copy(
                canSend = true,
                sendAccessControl = AnnouncementLevel.FULL
            ), tokenCap = baseStudentPermission.tokenCap.copy(canView = true),
            attendanceCap = baseStudentPermission.attendanceCap.copy(viewLevel = AttendanceLevel.FULL),
            menuPermission = baseStudentPermission.menuPermission.copy(canEdit = admin_level == AdminLevel.HEAD),
            countPermission = baseStudentPermission.countPermission.copy(canView = true),
            userCapabilities = baseStudentPermission.userCapabilities.copy(canEdit = true)
        )
    }
}

@Serializable
enum class Gender {
    MALE,
    FEMALE
}

@Serializable
enum class AdminLevel(val priority: Int) {
    HEAD(3),
    HEAD_DEPT(2),
    NORMAL(1),
    NONE(0);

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