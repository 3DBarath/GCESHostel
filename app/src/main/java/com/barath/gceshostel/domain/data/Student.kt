package com.barath.gceshostel.domain.data

open class Student(
    override val id: String,
    override val name: String,
    val dept: String,
    val year: Int,
    val gender: Gender,
    val attendance: Boolean,
) : User() {
    override val announcementCapabilities = object : AnnouncementCapabilities {
        override val canSend: Boolean = false
        override val canReceive: Boolean = true
        override val sendAccessControl: AnnouncementLevel = AnnouncementLevel.NONE
    }
    override val complaintCapabilities = object : ComplaintCapabilities {
        override val sendLevel: ComplaintType = ComplaintType.ALL
        override val receiveLevel: List<ComplaintType> = listOf(ComplaintType.MISSING_ITEM, ComplaintType.FLOOR)
    }
    override val reviewCapabilities = object : ReviewCap {
        override val canPost: Boolean = true
        override val canView: Boolean = true
    }
    override val attendanceCap = object : AttendanceCap {
        override val canPost: Boolean = true
        override val viewLevel: AttendanceLevel = AttendanceLevel.FULL
    }
    override val tokenCap: TokenCap = object : TokenCap{
        override val canPost: Boolean = true
        override val canView: Boolean = false
    }
}

enum class Gender {
    MALE,
    FEMALE
}