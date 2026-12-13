package com.barath.gceshostelserver.data.mapper

import com.barath.common.data.*
import com.barath.gceshostelserver.data.entity.StaffEntity
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.data.entity.UserEntity

fun UserEntity.toDomain(): User {
    return when (this) {

        is StudentEntity -> this.toDomain()

        is StaffEntity -> {
            val staffRole = when {
                this.role?.startsWith("STAFF_ADMIN") == true -> com.barath.common.data.StaffRole.STAFF_ADMIN
                // The developer administrator's staff account: the server grants it everything the
                // office has (DEV_ADMIN > STAFF_ADMIN), so the apps show it the office screens.
                this.role == "DEV_ADMIN" -> com.barath.common.data.StaffRole.STAFF_ADMIN
                this.role?.startsWith("STAFF_MESS") == true -> com.barath.common.data.StaffRole.STAFF_MESS
                this.role?.startsWith("STAFF_WARDEN") == true -> com.barath.common.data.StaffRole.STAFF_WARDEN
                this.role?.startsWith("STAFF_MAINTENANCE") == true -> com.barath.common.data.StaffRole.STAFF_MAINTENANCE
                this.role?.startsWith("STAFF_ELECTRICIAN") == true || this.role?.startsWith("STAFF_ELECTRITION") == true -> com.barath.common.data.StaffRole.STAFF_ELECTRICIAN
                // Normal staff, and any unknown role, get the least access (was: Warden).
                else -> com.barath.common.data.StaffRole.STAFF_NORMAL
            }
            
            Staff(
                id = this.id,
                name = this.name,
                role = staffRole,
                gender = this.gender
                    ?.uppercase()
                    ?.takeIf { it == Gender.MALE.name || it == Gender.FEMALE.name }
                    ?.let { Gender.valueOf(it) },
                department = this.department,
                phoneNumber = this.phoneNumber
            )
        }

        else -> throw IllegalArgumentException("Unknow User Type")

    }
}

fun StudentEntity.toDomain(): Student {
    return Student(
        id = this.id,
        name = this.name,
        dept = this.dept,
        year = this.year,
        attendance = this.attendance,
        gender = Gender.fromString(this.gender),
        admin_level = AdminLevel.fromString(this.admin_level),
        active_tokens = this.activeTokens.map { it.id.toString() },
        permanent_tokens = this.permanentTokens.toList(),
        isProfileComplete = this.isProfileComplete,
        isEnabled = this.isEnabled,
        disabledUntil = this.disabledUntil?.toString(),
        disableReason = this.disableReason,
        registerNumber = this.rollNumber?.toString(),
        studentType = com.barath.common.data.StudentType.fromString(this.studentType)
    )
}

fun User.toEntity(): UserEntity {
    return when (this) {
        is Student -> StudentEntity(
            id = this.id,
            name = this.name,
            password = "",
            dept = this.dept,
            year = this.year,
            gender = this.gender.name,
            attendance = this.attendance,
            admin_level = this.admin_level.name
        )

        is Staff -> {
            val roleStr = when (this.role) {
                com.barath.common.data.StaffRole.STAFF_ADMIN -> "STAFF_ADMIN"
                com.barath.common.data.StaffRole.STAFF_MESS -> "STAFF_MESS"
                com.barath.common.data.StaffRole.STAFF_WARDEN -> "STAFF_WARDEN"
                com.barath.common.data.StaffRole.STAFF_MAINTENANCE -> "STAFF_MAINTENANCE"
                com.barath.common.data.StaffRole.STAFF_ELECTRICIAN -> "STAFF_ELECTRICIAN"
                com.barath.common.data.StaffRole.STAFF_NORMAL -> "STAFF_NORMAL"
            }
            StaffEntity(id = this.id, name = this.name, password = "", role = roleStr)
        }
    }
}

