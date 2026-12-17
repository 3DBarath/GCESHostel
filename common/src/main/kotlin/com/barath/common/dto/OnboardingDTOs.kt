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
    /** Students choose MALE or FEMALE. Staff: ignored, the hostel office sets it when it adds them. */
    val gender: String = "",
    @field:NotBlank @field:Email(message = "Invalid email format")
    val email: String,
    @field:NotBlank @field:Size(min = 6, message = "Password must be at least 6 characters")
    val newPassword: String,
    @field:NotBlank(message = "Confirm password is required")
    val confirmPassword: String,
    /** Required: a 10-digit mobile number. */
    val phoneNumber: String? = null
)

/**
 * What first-time setup asks for, read with the temporary sign-in token. Staff do not choose
 * a gender: the hostel office sets it when it adds them. Email and mobile number are given
 * when already known (for example after the office reset a password), so they are not typed again.
 */
@Serializable
data class OnboardingForm(
    /** STAFF or STUDENT. */
    val kind: String,
    val askGender: Boolean,
    val email: String? = null,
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
