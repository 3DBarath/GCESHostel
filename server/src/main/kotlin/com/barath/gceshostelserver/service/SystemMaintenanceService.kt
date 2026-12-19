package com.barath.gceshostelserver.service

import org.slf4j.LoggerFactory
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional


@Service
class SystemMaintenanceService(
    private val jdbcTemplate: JdbcTemplate,
    private val userDisableService: UserDisableService
) {
    private val logger = LoggerFactory.getLogger(SystemMaintenanceService::class.java)


    @Scheduled(cron = "0 0 3 * * *", zone = "Asia/Kolkata")
    @SchedulerLock(name = "performDailyCleanup", lockAtMostFor = "10m", lockAtLeastFor = "30s")
    @Transactional
    fun performDailyCleanup() {
        logger.info("Starting Daily System Cleanup...")

        try {

            val sessionsDeleted = jdbcTemplate.queryForObject(
                "SELECT * FROM cleanup_old_sessions()",
                Int::class.java
            ) ?: 0
            logger.info("Cleaned up $sessionsDeleted inactive sessions")


            val tokensDeleted = jdbcTemplate.queryForObject(
                "SELECT * FROM cleanup_expired_tokens()",
                Int::class.java
            ) ?: 0
            logger.info("Cleaned up $tokensDeleted expired/revoked tokens")

        } catch (e: Exception) {
            logger.error("Daily cleanup failed: ${e.message}", e)
        }
    }


    @Scheduled(cron = "0 0 4 1 * *", zone = "Asia/Kolkata")
    @SchedulerLock(name = "performMonthlyCleanup", lockAtMostFor = "15m", lockAtLeastFor = "30s")
    @Transactional
    fun performMonthlyCleanup() {
        logger.info("Starting Monthly Archival...")

        try {

            val statsDeleted = jdbcTemplate.queryForObject(
                "SELECT * FROM cleanup_old_stats(12)",
                Int::class.java
            ) ?: 0
            logger.info("Deleted $statsDeleted old daily mess stats records")


            val reviewsArchived = jdbcTemplate.queryForObject(
                "SELECT * FROM archive_old_reviews(6)",
                Int::class.java
            ) ?: 0
            logger.info("Archived $reviewsArchived old reviews")

        } catch (e: Exception) {
            logger.error("Monthly archival failed: ${e.message}", e)
        }
    }


    @Scheduled(cron = "0 */10 * * * *", zone = "Asia/Kolkata")
    @SchedulerLock(name = "autoEnableExpiredUsers", lockAtMostFor = "5m", lockAtLeastFor = "30s")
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
