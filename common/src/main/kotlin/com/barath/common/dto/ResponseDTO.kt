package com.barath.common.dto

import com.barath.common.data.User
import kotlinx.serialization.Serializable

/**
 * Type-safe discriminator for authentication outcomes.
 *
 * Used in [AuthResponse.authStatus] to replace stringly-typed protocol messages
 * like `response.message == "ONBOARDING_REQUIRED"`. Both the server and client
 * use this shared enum, giving compile-time safety across the boundary.
 */
@Serializable
enum class AuthStatus {
    SUCCESS,
    ONBOARDING_REQUIRED,
    ERROR
}

@Serializable
data class MessageResponse(
    val message: String,
    val success: Boolean = false
)

@Serializable
data class AuthResponse(
    val success: Boolean = false,
    val message: String? = null,
    val user: User? = null,
    val token: String? = null,
    val refreshToken: String? = null,
    // Null-default preserves backward-compat with server responses that don't yet send this field.
    // Prefer checking authStatus over message strings wherever possible.
    val authStatus: AuthStatus? = null
)


@Serializable
data class ViewAttendanceResponse(
    val success: Boolean = false,
    val message: String,
    val attendanceData: List<SQLAttendance>? = null,
    val date: String = "",
    val dayOfWeek: String = ""
)

@Serializable
data class SQLAttendance(
    val year: Int = -1,
    val dept: String = "",
    val gender: String = "",
    val totalDeptWise: Int = -1,
    val presentCount: Int = -1
)

@Serializable
data class ViewTokenResponse(
    val success: Boolean = false,
    val message: String = "",
    val data: List<SQLToken>? = null
)

@Serializable
data class SQLToken(
    val name: String,
    val registerNumber: String? = null
)

