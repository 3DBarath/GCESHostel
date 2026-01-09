package com.barath.gceshostel.domain

sealed class Admin(val student: Student) : Student(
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
    }
}