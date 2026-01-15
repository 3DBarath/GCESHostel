package com.barath.common.dto

import kotlinx.serialization.Serializable

@Serializable
data class LoginRequest(
    val id: String,
    val password: String
)

@Serializable
data class AttendanceRequest(
    val id: String,
    val state: Boolean
)

@Serializable
data class MessageResponse(
    val message: String,
    val success: Boolean
)