package com.barath.common.dto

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