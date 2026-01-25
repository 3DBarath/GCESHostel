package com.barath.common.dto

import com.barath.common.data.Menu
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
data class ViewAttendanceResponse(
    val success: Boolean = false,
    val message: String,
    val attendanceData: List<SQLAttendance>? = null
)

@Serializable
data class SQLAttendance(
    val year: Int = -1,
    val dept: String = "",
    val gender: String = "",
    val totalDeptWise: Int = -1
)

@Serializable
data class ViewTokenResponse(
    val success: Boolean = false,
    val message: String = "",
    val data: List<SQLToken>? = null
)

@Serializable
data class SQLToken(
    val name: String
)

@Serializable
data class MenuResponse(
    val success: Boolean = false,
    val message: String = "",
    val menuData: List<Menu>? = null
)