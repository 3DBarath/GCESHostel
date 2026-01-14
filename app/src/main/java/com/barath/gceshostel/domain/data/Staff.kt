package com.barath.gceshostel.domain.data

data class Staff(override val id: String, override val name: String) : User() {
    override val announcementCapabilities = object : AnnouncementCapabilities {
        override val canReceive: Boolean = false
        override val canSend: Boolean = true
        override val sendAccessControl: AnnouncementLevel = AnnouncementLevel.ALL
    }

    override val complaintCapabilities = object : ComplaintCapabilities {
        override val sendLevel: ComplaintType = ComplaintType.NONE
        override val receiveLevel: List<ComplaintType> = listOf(ComplaintType.ALL)
    }

    override val reviewCapabilities = object : ReviewCap {
        override val canPost: Boolean = true
        override val canView: Boolean = false
    }

    override val attendanceCap = object : AttendanceCap {
        override val canPost: Boolean = false
        override val viewLevel: AttendanceLevel = AttendanceLevel.FULL
    }
    override val tokenCap: TokenCap = object : TokenCap{
        override val canPost: Boolean = false
        override val canView: Boolean = false
    }
}