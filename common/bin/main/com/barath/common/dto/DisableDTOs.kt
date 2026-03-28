package com.barath.common.dto

import kotlinx.serialization.Serializable


@Serializable
enum class DisableOption {
    CUSTOM,
    UNTIL_CHANGED
}


@Serializable
data class ToggleUserStatusRequest(
    val targetUserId: String,
    val enabled: Boolean,
    val disableOption: DisableOption? = null,
    val customDate: String? = null,
    val reason: String? = null
)


@Serializable
data class ToggleUserStatusResponse(
    val success: Boolean,
    val message: String,
    val isEnabled: Boolean,
    val disabledUntil: String? = null
)


@Serializable
data class DisableClassRequest(
    val dept: String,
    val year: Int,
    val enabled: Boolean,
    val disableOption: DisableOption? = null,
    val customDate: String? = null,
    val reason: String? = null
)


@Serializable
data class DisableYearRequest(
    val year: Int,
    val enabled: Boolean,
    val disableOption: DisableOption? = null,
    val customDate: String? = null,
    val reason: String? = null
)


@Serializable
data class BulkDisableResponse(
    val success: Boolean,
    val affectedCount: Int,
    val message: String
)
