package com.barath.gceshostel.data.local.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class GenderDto { MALE, FEMALE }
enum class Admin_LevelDto { HEAD, HEAD_LOWER, NORMAL }

@Serializable
sealed class UserDto

@Serializable
@SerialName("student")
data class StudentDto(
    val id: String,
    val name: String,
    val dept: String,
    val year: Int,
    val gender: GenderDto,
    val attendance: Boolean
) : UserDto()

@Serializable
@SerialName("admin")
data class AdminDto(
    val studentInner: StudentDto,
    val level: Admin_LevelDto
) : UserDto()

@Serializable
@SerialName("staff")
data class StaffDto(
    val id: String,
    val name: String
) : UserDto()