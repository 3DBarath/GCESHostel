package com.barath.gceshostel.data.local.model

import com.barath.gceshostel.domain.data.*

fun User.toDto(): UserDto {
    return when (this) {
        is Staff -> StaffDto(this.id, this.name)
        is Student -> this.toDto()
        is Admin -> TODO()
    }
}

fun Student.toDto(): UserDto {
    return StudentDto(
        id = this.id,
        name = this.name,
        dept = this.dept,
        year = this.year,
        attendance = this.attendance,
        gender = GenderDto.valueOf(this.gender.name)
    )
}

fun UserDto.toDomain(): User {
    return when (this) {
        is AdminDto -> {
            val student = this.studentInner.toDomain()
            Admin(
                student = student as Student,
                level = AdminLevel.valueOf(this.level.name)
            )
        }

        is StaffDto -> Staff(
            id = this.id,
            name = this.name
        )

        is StudentDto -> Student(
            id = this.id,
            name = this.name,
            dept = this.dept,
            year = this.year,
            gender = Gender.valueOf(this.gender.name),
            attendance = this.attendance
        )
    }
}