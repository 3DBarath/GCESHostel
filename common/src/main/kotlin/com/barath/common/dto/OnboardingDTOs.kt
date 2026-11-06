package com.barath.common.dto

import com.barath.common.data.User
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import kotlinx.serialization.Serializable

@Serializable
data class OnboardingRequest(
    val name: String = "",
    val gender: String = "",
    val email: String = "",
    @field:NotBlank @field:Size(min = 6, message = "Password must be at least 6 characters")
    val newPassword: String,
    @field:NotBlank(message = "Confirm password is required")
    val confirmPassword: String
)

@Serializable
data class OnboardingResponse(
    val success: Boolean = false,
    val message: String = "",
    val user: User? = null,
    val token: String? = null,
    val refreshToken: String? = null
)
