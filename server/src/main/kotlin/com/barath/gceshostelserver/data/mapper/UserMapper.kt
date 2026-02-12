package com.barath.gceshostelserver.data.mapper

import com.barath.common.data.*
import com.barath.gceshostelserver.data.entity.StaffEntity
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.data.entity.UserEntity

fun UserEntity.toDomain(): User {
    return when (this) {

        is StudentEntity -> Student(
            id = this.id,
            name = this.name,
            dept = this.dept,
            year = this.year,
            attendance = this.attendance,
            gender = Gender.valueOf(this.gender),
            admin_level = AdminLevel.valueOf(this.admin_level),
            active_tokens = this.activeTokens.map { it.id.toString() },
            permanent_tokens = this.permanentTokens.toList(),
            isProfileComplete = this.isProfileComplete,
            isEnabled = this.isEnabled,
            disabledUntil = this.disabledUntil?.toString(),
            disableReason = this.disableReason
        )

        is StaffEntity -> Staff(
            id = this.id,
            name = this.name
        )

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
        gender = Gender.valueOf(this.gender),
        admin_level = AdminLevel.valueOf(this.admin_level),
        active_tokens = this.activeTokens.map { it.tokenName },
        permanent_tokens = this.permanentTokens.toList(),
        isProfileComplete = this.isProfileComplete,
        isEnabled = this.isEnabled,
        disabledUntil = this.disabledUntil?.toString(),
        disableReason = this.disableReason
    )
}

fun User.toEntity(): UserEntity {
    return when (this) {
        is Student -> StudentEntity(
            id = this.id,
            name = this.name,
            password = "",  // Password not stored in domain model, only used during creation
            dept = this.dept,
            year = this.year,
            gender = this.gender.name,
            attendance = this.attendance,
            admin_level = this.admin_level.name
        )

        is Staff -> StaffEntity(id = this.id, name = this.name)
    }
}

