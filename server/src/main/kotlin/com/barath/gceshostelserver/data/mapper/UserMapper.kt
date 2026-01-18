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
            is_egg = this.is_egg,
            is_always_egg = this.is_always_egg,
            is_chicken = this.is_chicken,
            is_always_chicken = this.is_always_chicken,
            admin_level = AdminLevel.valueOf(this.admin_level)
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
        is_egg = this.is_egg,
        is_always_egg = this.is_always_egg,
        is_chicken = this.is_chicken,
        is_always_chicken = this.is_always_chicken,
        admin_level = AdminLevel.valueOf(this.admin_level)
    )
}

fun User.toEntity(): UserEntity {
    return when (this) {
        is Student -> StudentEntity(
            id = this.id,
            name = this.name,
            dept = this.dept,
            year = this.year,
            gender = this.gender.name,
            attendance = this.attendance,
            is_egg = this.is_egg,
            is_always_egg = this.is_always_egg,
            is_chicken = this.is_chicken,
            is_always_chicken = this.is_always_chicken,
            admin_level = this.admin_level.name
        )

        is Staff -> StaffEntity(id = this.id, name = this.name)
    }
}