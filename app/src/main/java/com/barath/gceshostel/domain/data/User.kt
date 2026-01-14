package com.barath.gceshostel.domain.data

sealed class User {
    abstract val id: String
    abstract val name: String
    abstract val announcementCapabilities: AnnouncementCapabilities
    abstract val complaintCapabilities: ComplaintCapabilities
    abstract val reviewCapabilities: ReviewCap
    abstract val attendanceCap: AttendanceCap
    abstract val tokenCap: TokenCap
}

interface AnnouncementCapabilities {
    val canSend: Boolean
    val canReceive: Boolean
    val sendAccessControl: AnnouncementLevel
}

interface ComplaintCapabilities {
    val sendLevel: ComplaintType
    val receiveLevel: List<ComplaintType>
}

interface ReviewCap {
    val canPost: Boolean
    val canView: Boolean
}
interface TokenCap {
    val canPost: Boolean
    val canView: Boolean
}
interface AttendanceCap {
    val canPost: Boolean
    val viewLevel: AttendanceLevel
}

enum class AnnouncementLevel {
    ALL,
    NONE,
    FULL
}

enum class AttendanceLevel {
    TOTAL,
    NONE,
    FULL
}

enum class ComplaintType {
    ELECTRIC,
    MISSING_ITEM,
    FLOOR,
    ALL,
    NONE
}