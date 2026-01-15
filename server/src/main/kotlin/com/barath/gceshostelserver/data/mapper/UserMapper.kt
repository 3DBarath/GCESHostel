package com.barath.gceshostelserver.data.mapper

import com.barath.common.data.*
import com.barath.gceshostelserver.data.entity.AdminEntity
import com.barath.gceshostelserver.data.entity.StaffEntity
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.data.entity.UserEntity

fun UserEntity.toDomain(): User {
    return when (this) {
        is AdminEntity -> Admin(
            id = this.id,
            name = this.name,
            dept = this.dept,
            year = this.year,
            attendance = this.attendance,
            gender = Gender.valueOf(this.gender),
            level = AdminLevel.valueOf(this.level)
        )


        is StudentEntity -> Student(
            id = this.id,
            name = this.name,
            dept = this.dept,
            year = this.year,
            attendance = this.attendance,
            gender = Gender.valueOf(this.gender)
        )


        is StaffEntity -> Staff(
            id = this.id,
            name = this.name
        )


        else -> throw IllegalArgumentException("Unknow User Type")

    }
}

fun User.toEntity(): UserEntity {
    return when (this) {
        is Admin -> AdminEntity(
            id = this.id,
            name = this.name,
            dept = this.dept,
            year = this.year,
            gender = this.gender.name,
            attendance = this.attendance,
            level = this.level.name
        )

        is Student -> StudentEntity(
            id = this.id,
            name = this.name,
            dept = this.dept,
            year = this.year,
            gender = this.gender.name,
            attendance = this.attendance
        )

        is Staff -> StaffEntity(id = this.id, name = this.name)
    }
}