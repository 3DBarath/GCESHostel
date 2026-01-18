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
    attendanceCap = AttendanceCap(canPost = true, viewLevel = AttendanceLevel.FULL),
    tokenCap = TokenCap(canPost = true)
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
    val is_egg: Boolean,
    val is_always_egg: Boolean,
    val is_chicken: Boolean,
    val is_always_chicken: Boolean,

    val admin_level: AdminLevel = AdminLevel.NONE
) : User() {
    override val permission: UserPermission = if (admin_level == AdminLevel.NONE) {
        baseStudentPermission
    } else
        baseStudentPermission.copy(
            announcementCapabilities = baseStudentPermission.announcementCapabilities.copy(
                canSend = true,
                sendAccessControl = AnnouncementLevel.FULL
            ), tokenCap = baseStudentPermission.tokenCap.copy(canView = true)
        )
}

@Serializable
enum class Gender {
    MALE,
    FEMALE
}

@Serializable
enum class AdminLevel {
    HEAD,
    HEAD_DEPT,
    NORMAL,
    NONE
}