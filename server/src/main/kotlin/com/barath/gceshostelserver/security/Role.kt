package com.barath.gceshostelserver.security

/**
 * Single source of truth for all user roles in the system.
 * Use `Role.X.name` when comparing with stored String role values.
 */
enum class Role {
    NONE,
    STUDENT,
    HEAD_DEPT,
    HEAD,
    STAFF_WARDEN,
    STAFF_ADMIN,
    STAFF_MAINTENANCE,
    STAFF_ELECTRICIAN,
    DEV_ADMIN;

    companion object {
        /** Safely parse a nullable String into a Role, defaulting to [NONE]. */
        fun from(value: String?): Role = values().find { it.name == value } ?: NONE
    }
}
