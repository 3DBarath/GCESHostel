package com.barath.common.dto

import com.barath.common.data.Gender
import com.barath.common.data.User
import kotlinx.serialization.Serializable

@Serializable
data class MessageResponse(
    val message: String,
    val success: Boolean = false
)

@Serializable
data class AuthResponse(
    val success: Boolean = false,
    val message: String? = null,
    val user: User? = null
)

@Serializable
data class GetAttendanceResponse(
    val message: String,
    val attendanceList: List<AttendanceStudent>? = null
)

@Serializable
data class AttendanceStudent(
    val id: String,
    val gender: Gender,
    val dept: String,
    val year: Int,
    val attendance: Boolean
)

@Serializable
data class ViewAttendanceResponse(
    val success: Boolean = false,
    val message: String,
    val attendanceData: List<SQLAttendance>? = null
)

@Serializable
data class SQLAttendance(
    val year: Int = -1,
    val dept: String = "",
    val totalDeptWise: Int = -1
)