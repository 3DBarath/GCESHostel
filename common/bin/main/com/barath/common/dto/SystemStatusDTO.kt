package com.barath.common.dto

import kotlinx.serialization.Serializable

@Serializable
data class SystemStatusResponse(
    val isAppLocked: Boolean,
    val lockMessage: String?
)

@Serializable
data class UpdateSystemStatusRequest(
    val isAppLocked: Boolean,
    val lockMessage: String?
)
