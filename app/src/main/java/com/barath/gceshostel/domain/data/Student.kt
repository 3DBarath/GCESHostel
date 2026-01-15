package com.barath.gceshostel.domain.data

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Immutable
@Serializable
sealed class BaseStudent() : User() {
    abstract val dept: String
    abstract val year: Int
    abstract val gender: Gender
    abstract val attendance: Boolean
}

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

@Immutable
@Serializable
@SerialName("student")
data class Student(
    override val id: String,
    override val name: String,
    override val dept: String,
    override val gender: Gender,
    override val year: Int,
    override val attendance: Boolean
) : BaseStudent() {
    override val permission: UserPermission get() = baseStudentPermission
}

@Immutable
@Serializable
enum class Gender {
    MALE,
    FEMALE
}