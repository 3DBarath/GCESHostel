package com.barath.gceshostelserver.service

import com.barath.gceshostelserver.data.entity.DailyMessStatsEntity
import com.barath.gceshostelserver.data.entity.json.DailyGenderStats
import com.barath.gceshostelserver.data.entity.json.MealStats
import com.barath.gceshostelserver.data.entity.NotificationLogEntity
import com.barath.gceshostelserver.repository.DailyMessStatsRepository
import com.barath.gceshostelserver.repository.MenuTokenRepository
import com.barath.gceshostelserver.repository.NotificationLogRepository
import com.barath.gceshostelserver.repository.StudentDailyStatusRepository
import com.barath.gceshostelserver.repository.SystemSettingsRepository
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.annotation.Isolation
import org.slf4j.LoggerFactory
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.*

@Service
class SmartFoodSchedulerService(
    private val studentDailyStatusRepository: StudentDailyStatusRepository,
    private val dailyMessStatsRepository: DailyMessStatsRepository,
    private val studentRepository: com.barath.gceshostelserver.repository.StudentRepository,
    private val fcmService: FCMService,
    private val notificationLogRepository: NotificationLogRepository,
    private val jdbcTemplate: org.springframework.jdbc.core.JdbcTemplate,
    private val menuTokenRepository: MenuTokenRepository,
    private val systemSettingsRepository: SystemSettingsRepository,
    private val selfProvider: org.springframework.beans.factory.ObjectProvider<SmartFoodSchedulerService>,
    private val awayService: com.barath.gceshostelserver.service.messreduction.MessReductionAwayService? = null
) {
    private val logger = LoggerFactory.getLogger(SmartFoodSchedulerService::class.java)

    @Scheduled(cron = "0 0 12 * * *", zone = "Asia/Kolkata")
    @SchedulerLock(name = "resetDailyStatus", lockAtMostFor = "5m", lockAtLeastFor = "30s")
    @Transactional
    fun resetDailyStatus() {
        try {
            val today = LocalDate.now(ZoneId.of("Asia/Kolkata")).dayOfWeek
            val targetDay = today.plus(2)

            logger.info("Running Noon Reset. Today is $today. Applying plan for $targetDay.")

            when (targetDay) {
                DayOfWeek.MONDAY -> studentDailyStatusRepository.resetToMonday()
                DayOfWeek.TUESDAY -> studentDailyStatusRepository.resetToTuesday()
                DayOfWeek.WEDNESDAY -> studentDailyStatusRepository.resetToWednesday()
                DayOfWeek.THURSDAY -> studentDailyStatusRepository.resetToThursday()
                DayOfWeek.FRIDAY -> studentDailyStatusRepository.resetToFriday()
                DayOfWeek.SATURDAY -> studentDailyStatusRepository.resetToSaturday()
                DayOfWeek.SUNDAY -> studentDailyStatusRepository.resetToSunday()
            }

            studentDailyStatusRepository.resetIsVerified()
            logger.info("Midnight reset completed successfully")
        } catch (e: Exception) {
            logger.error("CRITICAL: Midnight reset failed!", e)
            alertAdmins("Daily Reset Failed", "Midnight reset job failed. Manual intervention required.")
            throw e
        }
    }

    @Scheduled(cron = "0 0 0 * * *", zone = "Asia/Kolkata")
    @SchedulerLock(name = "resetPassedDayTokens", lockAtMostFor = "5m", lockAtLeastFor = "30s")
    @Transactional
    fun resetPassedDayTokens() {
        try {
            val yesterdayDate = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")).minusDays(1)
            val yesterdayDayName = yesterdayDate.dayOfWeek.name
            logger.info("Running Midnight Reset for passed day: $yesterdayDayName ($yesterdayDate)")
            
            // 1. Cancel the tokens of students who were away on an approved mess reduction
            // that day: they ate nothing in the hostel, so nothing is archived or billed.
            cancelTokensWhileAway(yesterdayDate, yesterdayDayName)

            // 2. Archive yesterday's active selections to student_token_history
            archiveActiveTokens(yesterdayDate, yesterdayDayName)
            
            // 3. Sync active tokens back to permanent default subscriptions
            syncActiveTokensFromPermanent(yesterdayDayName)
            
            logger.info("Midnight token reset and archiving completed successfully for $yesterdayDayName")
        } catch (e: Exception) {
            logger.error("CRITICAL: Midnight token reset and archiving failed!", e)
            alertAdmins("Token Reset/Archive Failed", "Midnight token reset/archive job failed. Manual intervention required.")
            throw e
        }
    }

    @Scheduled(cron = "0 0 11 * * *", zone = "Asia/Kolkata")
    @SchedulerLock(name = "takeSnapshot", lockAtMostFor = "5m", lockAtLeastFor = "30s")
    fun takeSnapshot() {
        try {
            (selfProvider.ifAvailable ?: this).takeSnapshotInternal()
            logger.info("Food count snapshot completed successfully")
        } catch (e: Exception) {
            logger.error("CRITICAL: Food count snapshot failed!", e)
            alertAdmins("Snapshot Failed", "Food count snapshot job failed. Kitchen may not have accurate counts.")
            throw e
        }
    }

    @Transactional(isolation = Isolation.SERIALIZABLE)
    fun takeSnapshotInternal() {
        val nextDayDate = LocalDate.now(ZoneId.of("Asia/Kolkata")).plusDays(1)
        val targetDay = nextDayDate.dayOfWeek

        if (dailyMessStatsRepository.existsByDate(nextDayDate)) {
            logger.warn("Snapshot for $nextDayDate already exists — skipping to prevent duplicate insert.")
            return
        }

        logger.info("Taking Snapshot for $nextDayDate ($targetDay)")


        // Students away on an approved mess reduction that day are not counted; those
        // marked away today who are back that day are.
        val away = com.barath.gceshostelserver.service.messreduction.MessReductionAwayService.inList(awayService?.awayOn(nextDayDate).orEmpty())
        val back = com.barath.gceshostelserver.service.messreduction.MessReductionAwayService.inList(awayService?.backBy(nextDayDate).orEmpty())

        val bfVerifiedStats = studentDailyStatusRepository.countVerifiedNextDayBreakfastByGender(away, back)
        val lnVerifiedStats = studentDailyStatusRepository.countVerifiedNextDayLunchByGender(away, back)
        val dnVerifiedStats = studentDailyStatusRepository.countVerifiedNextDayDinnerByGender(away, back)


        val passiveStats = when (targetDay) {
            DayOfWeek.MONDAY -> studentRepository.countUnverifiedDefaultsMonday(away, back)
            DayOfWeek.TUESDAY -> studentRepository.countUnverifiedDefaultsTuesday(away, back)
            DayOfWeek.WEDNESDAY -> studentRepository.countUnverifiedDefaultsWednesday(away, back)
            DayOfWeek.THURSDAY -> studentRepository.countUnverifiedDefaultsThursday(away, back)
            DayOfWeek.FRIDAY -> studentRepository.countUnverifiedDefaultsFriday(away, back)
            DayOfWeek.SATURDAY -> studentRepository.countUnverifiedDefaultsSaturday(away, back)
            DayOfWeek.SUNDAY -> studentRepository.countUnverifiedDefaultsSunday(away, back)
        }


        fun getActive(stats: List<Array<Any>>, gender: String): Int {
            return stats.find { it[0].toString().equals(gender, ignoreCase = true) }
                ?.get(1).toString().toIntOrNull() ?: 0
        }


        fun getPassive(gender: String, colIndex: Int): Int {
            return passiveStats.find { it[0].toString().equals(gender, ignoreCase = true) }
                ?.get(colIndex).toString().toIntOrNull() ?: 0
        }


        val m_bf_ver = getActive(bfVerifiedStats, "MALE")
        val m_bf_auto = getPassive("MALE", 1)
        val f_bf_ver = getActive(bfVerifiedStats, "FEMALE")
        val f_bf_auto = getPassive("FEMALE", 1)


        val m_ln_ver = getActive(lnVerifiedStats, "MALE")
        val m_ln_auto = getPassive("MALE", 2)
        val f_ln_ver = getActive(lnVerifiedStats, "FEMALE")
        val f_ln_auto = getPassive("FEMALE", 2)


        val m_dn_ver = getActive(dnVerifiedStats, "MALE")
        val m_dn_auto = getPassive("MALE", 3)
        val f_dn_ver = getActive(dnVerifiedStats, "FEMALE")
        val f_dn_auto = getPassive("FEMALE", 3)


        val total_unverified = getPassive("MALE", 4) + getPassive("FEMALE", 4)

        val stats = DailyMessStatsEntity(
            date = nextDayDate,
            stats = com.barath.gceshostelserver.data.entity.json.DailyMessStatsJson(
                male = DailyGenderStats(
                    breakfast = MealStats(m_bf_ver, m_bf_auto, m_bf_ver + m_bf_auto),
                    lunch = MealStats(m_ln_ver, m_ln_auto, m_ln_ver + m_ln_auto),
                    dinner = MealStats(m_dn_ver, m_dn_auto, m_dn_ver + m_dn_auto)
                ),
                female = DailyGenderStats(
                    breakfast = MealStats(f_bf_ver, f_bf_auto, f_bf_ver + f_bf_auto),
                    lunch = MealStats(f_ln_ver, f_ln_auto, f_ln_ver + f_ln_auto),
                    dinner = MealStats(f_dn_ver, f_dn_auto, f_dn_ver + f_dn_auto)
                ),
                unverified = total_unverified,
                groups = groupCounts(targetDay, away.toSet(), back.toSet())
            )
        )

        dailyMessStatsRepository.save(stats)


        val tokens = studentRepository.findAllAdminTokens()
            .filterNotNull()
            .filter { it.isNotBlank() }

        if (tokens.isNotEmpty()) {
            val today = LocalDate.now(ZoneId.of("Asia/Kolkata"))
            if (notificationLogRepository.existsByNotificationTypeAndReferenceDate("SNAPSHOT_NOTIFICATION", today)) {
                logger.info("Snapshot notification already sent today, skipping")
            } else {
                try {
                    notificationLogRepository.save(NotificationLogEntity(notificationType = "SNAPSHOT_NOTIFICATION", referenceDate = today))
                    fcmService.sendMulticastNotification(
                        tokens = tokens,
                        title = "Food Count Snapshot",
                        body = "Verified: ${m_bf_ver + f_bf_ver + m_ln_ver + f_ln_ver + m_dn_ver + f_dn_ver} | Auto: ${m_bf_auto + f_bf_auto + m_ln_auto + f_ln_auto + m_dn_auto + f_dn_auto}",
                        data = mapOf("screen" to "viewStatus")
                    )
                    logger.info("Snapshot notification sent to ${tokens.size} admins")
                } catch (e: Exception) {
                    logger.error("Failed to send snapshot notification: ${e.message}", e)
                    throw e
                }
            }
        }
    }

    @Scheduled(cron = "0 0 8 * * *", zone = "Asia/Kolkata")
    @SchedulerLock(name = "sendUnverifiedReminder", lockAtMostFor = "3m", lockAtLeastFor = "30s")
    @Transactional
    fun sendUnverifiedReminder() {
        logger.info("Sending Unverified Reminder (08:00)")
        sendReminderToUnverifiedInternal("UNVERIFIED_REMINDER_0800")
    }

    @Scheduled(cron = "0 0 9 * * *", zone = "Asia/Kolkata")
    @SchedulerLock(name = "sendUnverifiedReminder0900", lockAtMostFor = "3m", lockAtLeastFor = "30s")
    @Transactional
    fun sendUnverifiedReminder0900() {
        logger.info("Sending Unverified Reminder (09:00)")
        sendReminderToUnverifiedInternal("UNVERIFIED_REMINDER_0900")
    }

    @Scheduled(cron = "0 0 10 * * *", zone = "Asia/Kolkata")
    @SchedulerLock(name = "sendReminderToUnverified", lockAtMostFor = "3m", lockAtLeastFor = "30s")
    @Transactional
    fun sendReminderToUnverified() {
        logger.info("Sending Unverified Reminder (10:00)")
        sendReminderToUnverifiedInternal("UNVERIFIED_REMINDER_1000")
    }

    /**
     * Shared logic for reminder entry-points.
     * Kept private so it is never called through the Spring proxy — only
     * the three @Scheduled methods above are proxied (and eventually locked).
     */
    private fun sendReminderToUnverifiedInternal(notificationType: String) {
        val today = LocalDate.now(ZoneId.of("Asia/Kolkata"))
        if (notificationLogRepository.existsByNotificationTypeAndReferenceDate(notificationType, today)) {
            logger.info("Unverified reminder ($notificationType) already sent today, skipping")
            return
        }

        val tomorrow = today.plusDays(1)
        val tokens = studentRepository.findUnverifiedPresentTokens(
            com.barath.gceshostelserver.service.messreduction.MessReductionAwayService.inList(awayService?.awayOn(tomorrow).orEmpty()),
            com.barath.gceshostelserver.service.messreduction.MessReductionAwayService.inList(awayService?.backBy(tomorrow, today).orEmpty())
        )
            .filterNotNull()
            .filter { it.isNotBlank() }

        if (tokens.isNotEmpty()) {
            try {
                notificationLogRepository.save(NotificationLogEntity(notificationType = notificationType, referenceDate = today))
                fcmService.sendMulticastDataMessage(
                    tokens = tokens,
                    data = mapOf(
                        "type" to "FOOD_REMINDER",
                        "title" to "Action Required",
                        "body" to "You haven't verified your food status for tomorrow. Please confirm now.",
                        "screen" to "myStatus"
                    )
                )
                logger.info("Unverified reminder sent to ${tokens.size} students")
            } catch (e: Exception) {
                logger.error("Failed to send unverified reminder: ${e.message}", e)
                throw e
            }
        }
    }

    @Scheduled(cron = "0 5 10 * * *", zone = "Asia/Kolkata")
    @SchedulerLock(name = "requestBreakfastReview", lockAtMostFor = "3m", lockAtLeastFor = "30s")
    fun requestBreakfastReview() = sendMealReviewRequest(com.barath.common.dto.MealTime.BREAKFAST)

    @Scheduled(cron = "0 5 15 * * *", zone = "Asia/Kolkata")
    @SchedulerLock(name = "requestLunchReview", lockAtMostFor = "3m", lockAtLeastFor = "30s")
    fun requestLunchReview() = sendMealReviewRequest(com.barath.common.dto.MealTime.LUNCH)

    @Scheduled(cron = "0 10 21 * * *", zone = "Asia/Kolkata")
    @SchedulerLock(name = "requestDinnerReview", lockAtMostFor = "3m", lockAtLeastFor = "30s")
    fun requestDinnerReview() = sendMealReviewRequest(com.barath.common.dto.MealTime.DINNER)

    private fun sendMealReviewRequest(meal: com.barath.common.dto.MealTime) {
        try {
            val today = LocalDate.now(ZoneId.of("Asia/Kolkata"))
            val notificationType = "MEAL_REVIEW_${meal.name}"
            if (notificationLogRepository.existsByNotificationTypeAndReferenceDate(notificationType, today)) {
                logger.info("Meal review request ($notificationType) already sent today, skipping")
                return
            }

            val tokens = studentRepository.findOptedInMealTokens(
                today.dayOfWeek.name.lowercase(), meal.name.lowercase(),
                com.barath.gceshostelserver.service.messreduction.MessReductionAwayService.inList(awayService?.awayOn(today).orEmpty())
            )
                .filterNotNull().filter { it.isNotBlank() }

            if (tokens.isEmpty()) return

            notificationLogRepository.save(NotificationLogEntity(notificationType = notificationType, referenceDate = today))
            fcmService.sendMulticastDataMessage(
                tokens = tokens,
                data = mapOf(
                    "type" to "MEAL_REVIEW",
                    "mealTime" to meal.name,
                    "date" to today.toString()
                )
            )
            logger.info("Sent ${meal.name} review request to ${tokens.size} students")
        } catch (e: Exception) {
            logger.error("Failed to send ${meal.name} review request: ${e.message}", e)
        }
    }

    private fun alertAdmins(title: String, body: String) {
        try {
            val adminTokens = studentRepository.findAllAdminTokens()
                .filterNotNull()
                .filter { it.isNotBlank() }

            if (adminTokens.isNotEmpty()) {
                fcmService.sendMulticastNotification(
                    tokens = adminTokens,
                    title = "$title",
                    body = body,
                    data = mapOf("severity" to "CRITICAL")
                )
            }
        } catch (e: Exception) {
            logger.error("Failed to alert admins: ${e.message}", e)
        }
    }

    private fun syncActiveTokensFromPermanent(dayName: String) {
        logger.info("Syncing active tokens from permanent subscriptions for $dayName")
        
        // 1. Delete active tokens for this day, except halted ones so their
        // bookings survive the halt window (re-insert below skips halted).
        val deleteSql = """
            DELETE FROM student_active_tokens 
            WHERE token_id IN (SELECT id FROM menu_tokens WHERE day = ? AND is_halted = false)
        """.trimIndent()
        jdbcTemplate.update(deleteSql, dayName)
        
        // 2. Insert active tokens from permanent subscriptions for this day
        val insertSql = """
            INSERT INTO student_active_tokens (student_id, token_id)
            SELECT sps.student_id, mt.id
            FROM student_permanent_subscriptions sps
            JOIN menu_tokens mt ON sps.token_key = mt.id::text
            WHERE mt.day = ? AND mt.is_halted = false
        """.trimIndent()
        jdbcTemplate.update(insertSql, dayName)
    }

    /**
     * The same counts as the snapshot, per gender, year and department, so the
     * Office report can filter by year and department. Same rules: verified
     * choices for verified students, the weekly plan for the others.
     */
    private fun groupCounts(day: DayOfWeek, away: Set<String>, back: Set<String>): List<com.barath.gceshostelserver.data.entity.json.GroupMealStats> {
        val key = day.name.lowercase()
        data class Acc(var bf: Int = 0, var ln: Int = 0, var dn: Int = 0, var unverified: Int = 0)
        val acc = LinkedHashMap<Triple<String, Int, String>, Acc>()
        jdbcTemplate.query(
            """SELECT s.user_id, UPPER(COALESCE(s.gender, '')) AS gender, COALESCE(s.year, 0) AS year,
                      COALESCE(TRIM(s.dept), '') AS dept, s.attendance,
                      COALESCE(d.is_verified, false) AS verified,
                      COALESCE(d.next_day_bf, false) AS v_bf, COALESCE(d.next_day_ln, false) AS v_ln,
                      COALESCE(d.next_day_dn, false) AS v_dn,
                      w.student_id IS NOT NULL AS has_plan,
                      COALESCE((w.meal_preferences -> ? ->> 'breakfast')::boolean, false) AS p_bf,
                      COALESCE((w.meal_preferences -> ? ->> 'lunch')::boolean, false) AS p_ln,
                      COALESCE((w.meal_preferences -> ? ->> 'dinner')::boolean, false) AS p_dn
               FROM students s
               LEFT JOIN student_daily_status d ON d.student_id = s.user_id
               LEFT JOIN weekly_diet_plans w ON w.student_id = s.user_id""",
            org.springframework.jdbc.core.RowCallbackHandler { rs ->
                val id = rs.getString("user_id")
                if (id in away || !(rs.getBoolean("attendance") || id in back)) return@RowCallbackHandler
                val verified = rs.getBoolean("verified")
                if (!verified && !rs.getBoolean("has_plan")) return@RowCallbackHandler
                val a = acc.getOrPut(Triple(rs.getString("gender"), rs.getInt("year"), rs.getString("dept"))) { Acc() }
                if (verified) {
                    if (rs.getBoolean("v_bf")) a.bf++
                    if (rs.getBoolean("v_ln")) a.ln++
                    if (rs.getBoolean("v_dn")) a.dn++
                } else {
                    a.unverified++
                    if (rs.getBoolean("p_bf")) a.bf++
                    if (rs.getBoolean("p_ln")) a.ln++
                    if (rs.getBoolean("p_dn")) a.dn++
                }
            },
            key, key, key
        )
        return acc.map { (k, a) ->
            com.barath.gceshostelserver.data.entity.json.GroupMealStats(k.first, k.second, k.third, a.bf, a.ln, a.dn, a.unverified)
        }
    }

    /** Removes the day's booked tokens of students away on an approved mess reduction that day. */
    private fun cancelTokensWhileAway(date: LocalDate, dayName: String) {
        val away = awayService?.awayOn(date).orEmpty()
        if (away.isEmpty()) return
        val removed = away.sumOf { id ->
            jdbcTemplate.update(
                "DELETE FROM student_active_tokens WHERE student_id = ? AND token_id IN (SELECT id FROM menu_tokens WHERE day = ? AND is_halted = false)",
                id, dayName
            )
        }
        logger.info("Cancelled $removed tokens of ${away.size} students away on a mess reduction on $date")
    }

    private fun archiveActiveTokens(date: java.time.LocalDate, dayName: String) {
        logger.info("Archiving active tokens for $date ($dayName)")
        val archivedCount = jdbcTemplate.queryForObject(
            "SELECT * FROM archive_active_tokens_for_day(?, ?)",
            Int::class.java,
            date,
            dayName
        ) ?: 0
        logger.info("Archived $archivedCount active tokens for $date ($dayName)")
    }

    @Scheduled(cron = "0 0 * * * *", zone = "Asia/Kolkata")
    @SchedulerLock(name = "sendBeforeTokenLockReminder", lockAtMostFor = "5m", lockAtLeastFor = "30s")
    @Transactional
    fun sendBeforeTokenLockReminder() {
        try {
            // Send the reminder roughly 6 hours before a token's closing deadline.
            val pending = com.barath.gceshostelserver.util.TokenLockUtil.getClosingDeadlinesWithin(
                menuTokenRepository.findAll().filter { !it.isHalted },
                minMinutes = 5 * 60,
                maxMinutes = 7 * 60
            )

            if (pending.isEmpty()) {
                return
            }

            // Group by the closing datetime so we send one reminder per lock event.
            pending.groupBy { it.first }.forEach { (closingDateTime, pairs) ->
                val tokenNames = pairs.map { it.second.tokenName }.distinct().joinToString(", ")
                val mealDays = pairs.map { it.second.day }.distinct().joinToString(", ")

                val notificationType = "BEFORE_TOKEN_LOCK_${closingDateTime}"
                if (notificationLogRepository.existsByNotificationTypeAndReferenceDate(notificationType, closingDateTime.toLocalDate())) {
                    logger.info("Before-token-lock reminder already sent for ${closingDateTime}, skipping")
                    return@forEach
                }

                val fcmTokens = studentRepository.findAllPresentStudentTokens()
                    .filterNotNull()
                    .filter { it.isNotBlank() }

                if (fcmTokens.isNotEmpty()) {
                    notificationLogRepository.save(
                        NotificationLogEntity(
                            notificationType = notificationType,
                            referenceDate = closingDateTime.toLocalDate()
                        )
                    )
                    fcmService.sendMulticastNotification(
                        tokens = fcmTokens,
                        title = "Token Locking Soon",
                        body = "$tokenNames locks on ${closingDateTime.toLocalDate()} at ${closingDateTime.toLocalTime()}. Make sure to book before then!",
                        data = mapOf("screen" to "token")
                    )
                    logger.info("Sent before-token-lock reminder for $tokenNames ($mealDays) to ${fcmTokens.size} students")
                }
            }
        } catch (e: Exception) {
            logger.error("Failed to send before-token-lock reminder: ${e.message}", e)
            throw e
        }
    }
}
