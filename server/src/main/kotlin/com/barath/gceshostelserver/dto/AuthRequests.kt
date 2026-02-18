package com.barath.gceshostelserver.dto

data class ForgotPasswordRequest(
    val email: String,
    val platform: String = "WEB" // Default to WEB for backward compatibility
)

data class ResetPasswordRequest(
    val token: String,
    val newPassword: String
)
