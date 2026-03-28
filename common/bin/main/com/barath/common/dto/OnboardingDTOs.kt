package com.barath.common.dto

import com.barath.common.data.User
import kotlinx.serialization.Serializable

@Serializable
data class OnboardingRequest(
    val name: String,
    val gender: String,
    val email: String,
    val newPassword: String,
    val confirmPassword: String
)

@Serializable
data class OnboardingResponse(
    val success: Boolean = false,
    val message: String = "",
    val user: User? = null,
    val token: String? = null
)
