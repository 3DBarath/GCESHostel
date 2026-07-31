package com.barath.common.data

import com.fasterxml.jackson.annotation.JsonSubTypes
import com.fasterxml.jackson.annotation.JsonTypeInfo
import kotlinx.serialization.Serializable

@JsonTypeInfo(
    use = JsonTypeInfo.Id.NAME,
    include = JsonTypeInfo.As.PROPERTY,
    property = "type"
)
@JsonSubTypes(
    JsonSubTypes.Type(value = Student::class, name = "student"),
    JsonSubTypes.Type(value = Staff::class, name = "staff")
)
@Serializable
sealed class User {
    abstract val id: String
    abstract val name: String
    abstract val permission: UserPermission
}


@Serializable
data class UserPermission(
    val announcementCapabilities: AnnouncementCapabilities = AnnouncementCapabilities(),
    val complaintCapabilities: ComplaintCapabilities = ComplaintCapabilities(),
    val reviewCap: ReviewCap = ReviewCap(),
    val attendanceCap: AttendanceCap = AttendanceCap(),
    val tokenCap: TokenCap = TokenCap(),
    val menuPermission: MenuCap = MenuCap(),
    val countPermission: CountCapabilities = CountCapabilities(),
    val userCapabilities: UserCapabilities = UserCapabilities()
)

@Serializable
data class MenuCap(
    val canView: Boolean = false,
    val canEdit: Boolean = false
)

@Serializable
data class UserCapabilities(
    val canView: Boolean = false,
    val canEdit: Boolean = false
)

@Serializable
data class CountCapabilities(
    val canView: Boolean = false,
    val canEnter: Boolean = false
)

@Serializable
data class AnnouncementCapabilities(
    val canSend: Boolean = false,
    val canReceive: Boolean = false,
    val sendAccessControl: AnnouncementLevel = AnnouncementLevel.NONE
)


@Serializable
data class ComplaintCapabilities(
    val sendLevel: ComplaintType = ComplaintType.NONE,
    val receiveLevel: List<ComplaintType> = emptyList()
)


@Serializable
data class ReviewCap(
    val canPost: Boolean = false,
    val canView: Boolean = false
)


@Serializable
data class TokenCap(
    val canPost: Boolean = false,
    val canView: Boolean = false
)


@Serializable
data class AttendanceCap(
    val canPost: Boolean = false,
    val viewLevel: AttendanceLevel = AttendanceLevel.NONE
)


@Serializable
enum class AnnouncementLevel {
    ALL,
    NONE,
    FULL
}


@Serializable
enum class AttendanceLevel {
    TOTAL,
    NONE,
    FULL
}


@Serializable
enum class ComplaintType {
    ELECTRIC,
    MISSING_ITEM,
    FLOOR,
    GENERAL,
    ALL,
    NONE
}