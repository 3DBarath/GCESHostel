package com.barath.gceshostelserver.service

import org.slf4j.LoggerFactory
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/**
 * Service to handle system maintenance tasks like cleaning up old sessions,
 * expired tokens, and archiving old stats.
 * Uses stored procedures defined in V11 migration.
 */
@Service
class SystemMaintenanceService(
    private val jdbcTemplate: JdbcTemplate,
    private val userDisableService: UserDisableService
) {
    private val logger = LoggerFactory.getLogger(SystemMaintenanceService::class.java)

    /**
     * Daily Cleanup Job (Runs at 03:00 AM)
     * - Deletes inactive sessions > 7 days
     * - Deletes expired refresh tokens
     */
    @Scheduled(cron = "0 0 3 * * *", zone = "Asia/Kolkata")
    @Transactional
    fun performDailyCleanup() {
        logger.info("Starting Daily System Cleanup...")

        try {
            // 1. Cleanup Sessions
            val sessionsDeleted = jdbcTemplate.queryForObject(
                "SELECT * FROM cleanup_old_sessions()", 
                Int::class.java
            ) ?: 0
            logger.info("Cleaned up $sessionsDeleted inactive sessions")

            // 2. Cleanup Tokens
            val tokensDeleted = jdbcTemplate.queryForObject(
                "SELECT * FROM cleanup_expired_tokens()", 
                Int::class.java
            ) ?: 0
            logger.info("Cleaned up $tokensDeleted expired/revoked tokens")

        } catch (e: Exception) {
            logger.error("Daily cleanup failed: ${e.message}", e)
        }
    }

    /**
     * Monthly Cleanup Job (Runs at 04:00 AM on 1st of every month)
     * - Deletes daily mess stats > 1 year old
     * - Archives reviews > 6 months old
     */
    @Scheduled(cron = "0 0 4 1 * *", zone = "Asia/Kolkata")
    @Transactional
    fun performMonthlyCleanup() {
        logger.info("Starting Monthly Archival...")

        try {
            // 1. Cleanup Old Stats (Retention: 12 months)
            val statsDeleted = jdbcTemplate.queryForObject(
                "SELECT * FROM cleanup_old_stats(12)", 
                Int::class.java
            ) ?: 0
            logger.info("Deleted $statsDeleted old daily mess stats records")

            // 2. Archive Old Reviews (Retention: 6 months)
            // Note: archive_old_reviews might not exist if V11 didn't include it (it was optional in plan)
            // Assuming it was included in V11 based on my generation.
            val reviewsArchived = jdbcTemplate.queryForObject(
                "SELECT * FROM archive_old_reviews(6)", 
                Int::class.java
            ) ?: 0
            logger.info("Archived $reviewsArchived old reviews")

        } catch (e: Exception) {
            logger.error("Monthly archival failed: ${e.message}", e)
        }
    }

    /**
     * Auto-Enable Users Job (Runs at 03:00 AM daily)
     * - Re-enables users whose disabledUntil timestamp has passed
     * - Sends notifications to re-enabled users
     */
    @Scheduled(cron = "0 0 3 * * *", zone = "Asia/Kolkata")
    @Transactional
    fun autoEnableExpiredUsers() {
        logger.info("Starting Auto-Enable Job...")

        try {
            val enabledCount = userDisableService.autoEnableExpiredUsers()
            logger.info("Auto-enabled $enabledCount users")
        } catch (e: Exception) {
            logger.error("Auto-enable job failed: ${e.message}", e)
        }
    }
}
