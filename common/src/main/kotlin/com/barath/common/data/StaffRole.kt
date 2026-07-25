package com.barath.common.data

import kotlinx.serialization.Serializable

@Serializable
enum class StaffRole {
    STAFF_ADMIN,         // Full access
    STAFF_MESS,          // Food/menu/attendance only
    STAFF_WARDEN,        // Student management + attendance
    STAFF_MAINTENANCE,   // Complaints management
    STAFF_ELECTRICIAN,   // Electrical complaints only
    STAFF_NORMAL;        // No student access

    /** Human-readable display name shown throughout the UI. */
    val displayName: String
        get() = when (this) {
            STAFF_ADMIN -> "Staff Admin"
            STAFF_MESS -> "Mess Staff"
            STAFF_WARDEN -> "Warden"
            STAFF_MAINTENANCE -> "Maintenance"
            STAFF_ELECTRICIAN -> "Electrician"
            STAFF_NORMAL -> "Staff"
        }
}
