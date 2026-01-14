package com.barath.gceshostel.domain.data

data class Admin(val student: Student, val level: AdminLevel) : Student(
    id = student.id,
    name = student.name,
    year = student.year,
    attendance = student.attendance,
    gender = student.gender,
    dept = student.dept
) {
    override val announcementCapabilities = object : AnnouncementCapabilities {
        override val canReceive: Boolean = true
        override val canSend: Boolean = true
        override val sendAccessControl: AnnouncementLevel = AnnouncementLevel.FULL
    }
    override val tokenCap: TokenCap = object : TokenCap{
        override val canView: Boolean = true
        override val canPost: Boolean = true
    }
}

enum class AdminLevel {
    HEAD,
    HEAD_LOWER,
    NORMAL
}