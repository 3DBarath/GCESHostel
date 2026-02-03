package com.barath.common.config

/**
 * Centralized configuration and constants for the entire application.
 * This ensures Single Source of Truth (SSOT) between :app and :server modules.
 */
object AppConfig {
    
    // ===== Date & Time Formats =====
    
    /**
     * Standard date format for API communication (ISO 8601)
     * Example: "2026-02-04"
     */
    const val API_DATE_FORMAT = "yyyy-MM-dd"
    
    /**
     * Full datetime format for API communication (ISO 8601)
     * Example: "2026-02-04T01:24:32"
     */
    const val API_DATETIME_FORMAT = "yyyy-MM-dd'T'HH:mm:ss"
    
    /**
     * User-friendly date format for display
     * Example: "04 Feb 2026"
     */
    const val DISPLAY_DATE_FORMAT = "dd MMM yyyy"
    
    /**
     * Time-only format
     * Example: "21:00"
     */
    const val TIME_FORMAT = "HH:mm"
    
    
    // ===== Business Logic Constants =====
    
    /**
     * Cutoff time for meal bookings (9 PM)
     */
    const val MEAL_CUTOFF_TIME = "21:00"
    
    
    // ===== Notification Topics =====
    
    /**
     * FCM topic for broadcast announcements to all users
     */
    const val TOPIC_ANNOUNCEMENTS_ALL = "announcements_all"
    
    
    // ===== API Configuration =====
    
    /**
     * Maximum number of retry attempts for network requests
     */
    const val MAX_RETRY_ATTEMPTS = 3
    
    /**
     * Network timeout in milliseconds
     */
    const val NETWORK_TIMEOUT_MS = 30_000L
}
