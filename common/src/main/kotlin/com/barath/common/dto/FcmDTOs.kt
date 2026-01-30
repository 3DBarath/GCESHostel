package com.barath.common.dto

import kotlinx.serialization.Serializable

@Serializable
data class FcmTokenRequest(
    val token: String
)

@Serializable
data class NotificationRequest(
    val targetUserId: String,
    val title: String,
    val body: String
)
