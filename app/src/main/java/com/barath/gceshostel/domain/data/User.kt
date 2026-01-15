package com.barath.gceshostel.domain.data

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Immutable
@Serializable
sealed class User {
    abstract val id: String
    abstract val name: String
    abstract val permission: UserPermission
}

@Immutable
@Serializable
data class UserPermission(
    val announcementCapabilities: AnnouncementCapabilities = AnnouncementCapabilities(),
    val complaintCapabilities: ComplaintCapabilities = ComplaintCapabilities(),
    val reviewCap: ReviewCap = ReviewCap(),
    val attendanceCap: AttendanceCap = AttendanceCap(),
    val tokenCap: TokenCap = TokenCap()
)

@Immutable
@Serializable
data class AnnouncementCapabilities(
    val canSend: Boolean = false,
    val canReceive: Boolean = false,
    val sendAccessControl: AnnouncementLevel = AnnouncementLevel.NONE
)

@Immutable
@Serializable
data class ComplaintCapabilities(
    val sendLevel: ComplaintType = ComplaintType.NONE,
    val receiveLevel: List<ComplaintType> = emptyList()
)

@Immutable
@Serializable
data class ReviewCap(
    val canPost: Boolean = false,
    val canView: Boolean = false
)

@Immutable
@Serializable
data class TokenCap(
    val canPost: Boolean = false,
    val canView: Boolean = false
)

@Immutable
@Serializable
data class AttendanceCap(
    val canPost: Boolean = false,
    val viewLevel: AttendanceLevel = AttendanceLevel.NONE
)

@Immutable
@Serializable
enum class AnnouncementLevel {
    ALL,
    NONE,
    FULL
}

@Immutable
@Serializable
enum class AttendanceLevel {
    TOTAL,
    NONE,
    FULL
}

@Immutable
@Serializable
enum class ComplaintType {
    ELECTRIC,
    MISSING_ITEM,
    FLOOR,
    ALL,
    NONE
}