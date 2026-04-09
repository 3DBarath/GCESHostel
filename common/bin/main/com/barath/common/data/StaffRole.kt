package com.barath.common.data

import kotlinx.serialization.Serializable

@Serializable
enum class StaffRole {
    STAFF_ADMIN,    // Full access
    STAFF_MESS,     // Food/menu/attendance only
    STAFF_WARDEN,   // Student management + attendance
    STAFF_MAINTENANCE, // Complaints management
    STAFF_ELECTRITION,   // Electrical complaints only
    STAFF_NORMAL    // No student access
}
