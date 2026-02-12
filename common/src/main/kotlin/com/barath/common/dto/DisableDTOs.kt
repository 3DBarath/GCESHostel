package com.barath.common.dto

import kotlinx.serialization.Serializable

/**
 * Disable option for user accounts
 */
@Serializable
enum class DisableOption {
    CUSTOM,         // Disable until a specific date
    UNTIL_CHANGED   // Disable until manually re-enabled
}

/**
 * Request to toggle individual user enabled status
 */
@Serializable
data class ToggleUserStatusRequest(
    val targetUserId: String,
    val enabled: Boolean,
    val disableOption: DisableOption? = null,  // Required when disabling
    val customDate: String? = null,            // ISO date string, required when disableOption = CUSTOM
    val reason: String? = null                 // Optional reason for disabling
)

/**
 * Response for toggle user status operation
 */
@Serializable
data class ToggleUserStatusResponse(
    val success: Boolean,
    val message: String,
    val isEnabled: Boolean,
    val disabledUntil: String? = null  // ISO date string
)

/**
 * Request to disable an entire class (dept + year, both genders)
 * Only HEAD can use this
 */
@Serializable
data class DisableClassRequest(
    val dept: String,
    val year: Int,
    val enabled: Boolean,
    val disableOption: DisableOption? = null,
    val customDate: String? = null,
    val reason: String? = null
)

/**
 * Request to disable an entire year (all depts, both genders)
 * Only HEAD can use this
 */
@Serializable
data class DisableYearRequest(
    val year: Int,
    val enabled: Boolean,
    val disableOption: DisableOption? = null,
    val customDate: String? = null,
    val reason: String? = null
)

/**
 * Response for bulk disable operations
 */
@Serializable
data class BulkDisableResponse(
    val success: Boolean,
    val affectedCount: Int,
    val message: String
)
