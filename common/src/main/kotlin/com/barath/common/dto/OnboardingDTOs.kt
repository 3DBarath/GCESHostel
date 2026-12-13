package com.barath.common.dto

import com.barath.common.data.User
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import kotlinx.serialization.Serializable

@Serializable
data class OnboardingRequest(
    @field:NotBlank(message = "Name is required")
    val name: String,
    @field:NotBlank(message = "Gender is required")
    val gender: String,
    @field:NotBlank @field:Email(message = "Invalid email format")
    val email: String,
    @field:NotBlank @field:Size(min = 6, message = "Password must be at least 6 characters")
    val newPassword: String,
    @field:NotBlank(message = "Confirm password is required")
    val confirmPassword: String,
    /** Required for students: a 10-digit mobile number. Ignored for staff. */
    val phoneNumber: String? = null
)

@Serializable
data class OnboardingResponse(
    val success: Boolean = false,
    val message: String = "",
    val user: User? = null,
    val token: String? = null,
    val refreshToken: String? = null
)
