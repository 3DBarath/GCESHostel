package com.barath.common.dto

import kotlinx.serialization.Serializable
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

@Serializable
data class LoginRequest(
    @field:NotBlank(message = "Identifier is required")
    val identifier: String = "",   // accepts roll number OR register number
    @field:NotBlank(message = "Password is required")
    val password: String = "",
    val fcmToken: String? = null,
    val deviceId: String? = null
)

@Serializable
data class AttendanceRequest(
    @field:NotBlank
    val id: String,
    val state: Boolean
)

@Serializable
data class TokenRequest(
    @field:NotBlank
    val id: String,
    @field:NotBlank
    val tokenName: String,
    val isToken: Boolean,
    val isAlwaysToken: Boolean,
    val tokenId: Long? = null
)

@Serializable
data class ViewTokenRequest(
    val year: Int = 0,
    val dept: String = "",
    val gender: String = "",
    @field:NotBlank
    val tokenName: String = "",
    val date: String? = null,
    val day: String? = null
)

@Serializable
data class BundleAddRequest @JvmOverloads constructor(
    val headId: String = "",
    @field:NotBlank(message = "Start Register Number / Sequence is required")
    val startRegNo: String,
    @field:NotBlank(message = "End Register Number / Sequence is required")
    val endRegNo: String,
    @field:NotBlank(message = "Department is required")
    val dept: String,
    val year: Int,
    @field:NotBlank(message = "Gender is required")
    val gender: String,
    val excludeRegNos: List<String> = emptyList(),
    /** Hostel admission (optional): NEW, LATERAL, TRANSFER, REJOIN or OTHER. */
    val admissionCategory: String? = null,
    /** First day in the hostel, YYYY-MM-DD (optional; billing asks for it when missing). */
    val joinedOn: String? = null,
    val admissionNote: String? = null
)

@Serializable
data class RefreshTokenRequest(
    val refreshToken: String?
)

@Serializable
data class ForgotPasswordRequest(
    @field:NotBlank @field:Email(message = "Invalid email format")
    val email: String,
    val platform: String = "APP"
)

@Serializable
data class ResetPasswordRequest(
    @field:NotBlank(message = "Reset token is required")
    val token: String,
    @field:NotBlank @field:Size(min = 6, message = "Password must be at least 6 characters")
    val newPassword: String
)

@Serializable
data class VerifyStudentRequest(
    @field:NotBlank
    val registerNo: String = "",
    @field:NotBlank
    val password: String = ""
)