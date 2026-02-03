package com.barath.common.dto

import kotlinx.serialization.Serializable

@Serializable
data class FcmTokenRequest(
    val userId: String,
    val token: String
)

@Serializable
data class NotificationRequest(
    val targetUserId: String,
    val title: String,
    val body: String
)

@Serializable
data class NotificationTargetRequest(
    val title: String,
    val body: String,
    val roles: List<String>? = null,
    val years: List<Int>? = null,
    val depts: List<String>? = null,
    val genders: List<String>? = null
)
