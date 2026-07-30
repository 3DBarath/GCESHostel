package com.barath.gceshostel.ui.util

private val UUID_REGEX = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")

/**
 * Returns true if the string represents a raw UUID or internal device UUID.
 */
fun String?.isUuid(): Boolean {
    if (this.isNullOrBlank()) return false
    val clean = this.trim()
    return clean.startsWith("uuid_", ignoreCase = true) || UUID_REGEX.matches(clean)
}

/**
 * Formats a register number and fallback ID into a user-friendly display string.
 * Ensures raw UUIDs are never exposed in the UI.
 */
fun formatDisplayId(registerNumber: String?, fallbackId: String? = null): String {
    val cleanReg = registerNumber?.trim()
    if (!cleanReg.isNullOrEmpty() && cleanReg != "null" && !cleanReg.isUuid()) {
        return cleanReg
    }
    val cleanFallback = fallbackId?.trim()
    if (!cleanFallback.isNullOrEmpty() && cleanFallback != "null" && !cleanFallback.isUuid()) {
        return cleanFallback
    }
    return ""
}
