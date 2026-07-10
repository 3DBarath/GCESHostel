package com.barath.common.dto

import kotlinx.serialization.Serializable

@Serializable
data class LoginRequest(
    val identifier: String = "",   // accepts roll number OR register number
    val id: String = "",            // TODO(CLEANUP): Remove after app vNEXT is fully rolled out
    val password: String,
    val fcmToken: String? = null,
    val deviceId: String? = null
)

@Serializable
data class AttendanceRequest(
    val id: String,
    val state: Boolean
)

@Serializable
data class TokenRequest(
    val id: String,
    val tokenName: String,
    val isToken: Boolean,
    val isAlwaysToken: Boolean,
    val tokenId: Long? = null
)

@Serializable
data class ViewTokenRequest(
    val year: Int,
    val dept: String,
    val gender: String,
    val tokenName: String
)

@Serializable
data class BundleAddRequest(
    val headId: String,
    val startRegNo: String,
    val endRegNo: String,
    val dept: String,
    val year: Int,
    val gender: String,
    val excludeRegNos: List<String> = emptyList()
)

@Serializable
data class RefreshTokenRequest(
    val refreshToken: String?
)

@Serializable
data class ForgotPasswordRequest(
    val email: String,
    val platform: String = "APP"
)

@Serializable
data class ResetPasswordRequest(
    val token: String,
    val newPassword: String
)

@Serializable
data class VerifyStudentRequest(
    val registerNo: String? = null,
    val rollNo: String? = null,
    val dept: String,
    val gender: String
)