package com.barath.gceshostel.domain

open class Student(
    override val id: String,
    override val name: String,
    val dept: String,
    val year: Int,
    val gender: Gender,
    val attendance: Int
) : User() {
    override val announcementCapabilities = object : AnnouncementCapabilities {
        override val canSend: Boolean = false
        override val canReceive: Boolean = true
    }
    override val complaintCapabilities = object : ComplaintCapabilities {
        override val canReceive: Boolean = false
        override val canSend: Boolean = true
    }
}

enum class Gender {
    Male,
    Female
}