package com.barath.gceshostelserver.data.mapper

import com.barath.common.data.*
import com.barath.gceshostelserver.data.entity.*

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
            active_tokens = this.activeTokens.map { it.tokenKey },
            permanent_tokens = this.permanentTokens.toList()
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
        active_tokens = this.activeTokens.map { it.tokenKey },
        permanent_tokens = this.permanentTokens.toList()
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
            admin_level = this.admin_level.name
        )

        is Staff -> StaffEntity(id = this.id, name = this.name)
    }
}

fun MenuEntity.toDomain(): Menu {
    return Menu(
        mealTime = this.mealTime.name,
        monday = this.monday,
        tuesday = this.tuesday,
        wednesday = this.wednesday,
        thursday = this.thursday,
        friday = this.friday,
        saturday = this.saturday,
        sunday = this.sunday
    )
}

fun Menu.toEntity(): MenuEntity {
    return MenuEntity(
        mealTime = MealTime.valueOf(this.mealTime),
        monday = this.monday,
        tuesday = this.tuesday,
        wednesday = this.wednesday,
        thursday = this.thursday,
        friday = this.friday,
        saturday = this.saturday,
        sunday = this.sunday
    )
}