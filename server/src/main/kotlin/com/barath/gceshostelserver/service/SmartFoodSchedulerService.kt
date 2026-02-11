package com.barath.gceshostelserver.service

import com.barath.gceshostelserver.data.entity.DailyMessStatsEntity
import com.barath.gceshostelserver.repository.DailyMessStatsRepository
import com.barath.gceshostelserver.repository.StudentDailyStatusRepository
import jakarta.transaction.Transactional
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.*

@Service
class SmartFoodSchedulerService(
    private val studentDailyStatusRepository: StudentDailyStatusRepository,
    private val dailyMessStatsRepository: DailyMessStatsRepository,
    private val studentRepository: com.barath.gceshostelserver.repository.StudentRepository,
    private val fcmService: FCMService
) {
    private val logger = LoggerFactory.getLogger(SmartFoodSchedulerService::class.java)

    /**
     * The Reset: Runs at Midnight (00:00).
     * Updates 'next day' status based on the *current* day (which is the preparation day for tomorrow).
     * Wait, if it runs at Midnight (Start of Day), e.g. Monday 00:00:
     * This is technically Monday Morning. The "Next Day" relative to "Today" (Mon) is Tuesday.
     * So Mon 00:00 -> Update Next Day to TUESDAY's plan.
     */
    @Scheduled(cron = "0 0 0 * * *", zone = "Asia/Kolkata")
    fun resetDailyStatus() {
        try {
            resetDailyStatusInternal()
            logger.info("Midnight reset completed successfully")
        } catch (e: Exception) {
            logger.error("CRITICAL: Midnight reset failed!", e)
            alertAdmins("Daily Reset Failed", "Midnight reset job failed. Manual intervention required.")
            throw e
        }
    }

    @Transactional
    private fun resetDailyStatusInternal() {
        val today = LocalDate.now().dayOfWeek
        val targetDay = today.plus(1)

        logger.info("Running Midnight Reset. Today is $today. Applying plan for $targetDay.")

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
    }

    /**
     * The Snapshot: Runs at 9:00 PM (21:00).
     * Counts the true flags for the *next day* (which was set yesterday/today) and saves stats.
     * Wait, stats are usually dealing with consumption.
     * If this is specific to "Smart Food Planning", maybe it's predicting tomorrow's count?
     * Or is it finalizing today's count?
     * The instruction says: "Count all true flags in StudentDailyStatus, save to DailyMessStatsEntity."
     * StudentDailyStatus contains "next_day_bf".
     * If I run this at 9 PM on Monday:
     * StudentDailyStatus has the plan for TUESDAY (because users might have edited it during the day).
     * So this snapshot effectively records "Expected Consumption for Tuesday" *on* Monday.
     * But the Stats Entity has a 'date' column. Should that be Monday or Tuesday?
     * Usually stats are 'for a specific date'. If I want to know how many ate on Tuesday, I check Tuesday's record.
     * So I should save this with date = Tomorrow.
     */
    @Scheduled(cron = "0 0 11 * * *", zone = "Asia/Kolkata")
    fun takeSnapshot() {
        try {
            takeSnapshotInternal()
            logger.info("Food count snapshot completed successfully")
        } catch (e: Exception) {
            logger.error("CRITICAL: Food count snapshot failed!", e)
            alertAdmins("Snapshot Failed", "Food count snapshot job failed. Kitchen may not have accurate counts.")
            throw e
        }
    }

    @org.springframework.transaction.annotation.Transactional(isolation = Isolation.SERIALIZABLE)
    private fun takeSnapshotInternal() {
        val nextDayDate = LocalDate.now().plusDays(1)
        val targetDay = nextDayDate.dayOfWeek
        logger.info("Taking Snapshot for $nextDayDate ($targetDay)")

        // 1. Get Active YES Votes (From Daily Status Table - Verified Only)
        // Note: The original requirement said 'countNextDayBreakfastByGender' returns Active YES.
        // We added specific methods for Verified Only to be safe.
        val bfVerifiedStats = studentDailyStatusRepository.countVerifiedNextDayBreakfastByGender()
        val lnVerifiedStats = studentDailyStatusRepository.countVerifiedNextDayLunchByGender()
        val dnVerifiedStats = studentDailyStatusRepository.countVerifiedNextDayDinnerByGender()

        // 2. Get Passive Defaults (From Student Table + Weekly Plan)
        // We select the method based on the target day.
        val passiveStats = when (targetDay) {
            DayOfWeek.MONDAY -> studentRepository.countUnverifiedDefaultsMonday()
            DayOfWeek.TUESDAY -> studentRepository.countUnverifiedDefaultsTuesday()
            DayOfWeek.WEDNESDAY -> studentRepository.countUnverifiedDefaultsWednesday()
            DayOfWeek.THURSDAY -> studentRepository.countUnverifiedDefaultsThursday()
            DayOfWeek.FRIDAY -> studentRepository.countUnverifiedDefaultsFriday()
            DayOfWeek.SATURDAY -> studentRepository.countUnverifiedDefaultsSaturday()
            DayOfWeek.SUNDAY -> studentRepository.countUnverifiedDefaultsSunday()
        }

        // Helper functions to extract data safely
        // Stats List<Array<Any>>: [Gender, Count]
        fun getActive(stats: List<Array<Any>>, gender: String): Int {
            return stats.find { it[0].toString().equals(gender, ignoreCase = true) }
                ?.get(1).toString().toIntOrNull() ?: 0
        }

        // Passive Stats List<Array<Any>>: [Gender, BF, LN, DN, TotalStudents]
        // colIndex: 1=BF, 2=LN, 3=DN, 4=TotalStudents
        fun getPassive(gender: String, colIndex: Int): Int {
            return passiveStats.find { it[0].toString().equals(gender, ignoreCase = true) }
                ?.get(colIndex).toString().toIntOrNull() ?: 0
        }

        // 3. Construct Stats
        // Breakfast
        val m_bf_ver = getActive(bfVerifiedStats, "MALE")
        val m_bf_auto = getPassive("MALE", 1)
        val f_bf_ver = getActive(bfVerifiedStats, "FEMALE")
        val f_bf_auto = getPassive("FEMALE", 1)

        // Lunch
        val m_ln_ver = getActive(lnVerifiedStats, "MALE")
        val m_ln_auto = getPassive("MALE", 2)
        val f_ln_ver = getActive(lnVerifiedStats, "FEMALE")
        val f_ln_auto = getPassive("FEMALE", 2)

        // Dinner
        val m_dn_ver = getActive(dnVerifiedStats, "MALE")
        val m_dn_auto = getPassive("MALE", 3)
        val f_dn_ver = getActive(dnVerifiedStats, "FEMALE")
        val f_dn_auto = getPassive("FEMALE", 3)

        // Total Unverified (Column 4)
        val total_unverified = getPassive("MALE", 4) + getPassive("FEMALE", 4)

        val stats = DailyMessStatsEntity(
            date = nextDayDate,

            // Breakfast
            male_bf_verified = m_bf_ver,
            male_bf_auto = m_bf_auto,
            male_bf_total = m_bf_ver + m_bf_auto,

            female_bf_verified = f_bf_ver,
            female_bf_auto = f_bf_auto,
            female_bf_total = f_bf_ver + f_bf_auto,

            // Lunch
            male_ln_verified = m_ln_ver,
            male_ln_auto = m_ln_auto,
            male_ln_total = m_ln_ver + m_ln_auto,

            female_ln_verified = f_ln_ver,
            female_ln_auto = f_ln_auto,
            female_ln_total = f_ln_ver + f_ln_auto,

            // Dinner
            male_dn_verified = m_dn_ver,
            male_dn_auto = m_dn_auto,
            male_dn_total = m_dn_ver + m_dn_auto,

            female_dn_verified = f_dn_ver,
            female_dn_auto = f_dn_auto,
            female_dn_total = f_dn_ver + f_dn_auto,

            total_unverified_students = total_unverified
        )

        dailyMessStatsRepository.save(stats)
        
        // Send notification to admins with null safety
        val tokens = studentRepository.findAllAdminTokens()
            .filterNotNull()
            .filter { it.isNotBlank() }
            
        if (tokens.isNotEmpty()) {
            try {
                fcmService.sendMulticastNotification(
                    tokens = tokens,
                    title = "Food Count Snapshot",
                    body = "Verified: ${m_bf_ver + f_bf_ver + m_ln_ver + f_ln_ver + m_dn_ver + f_dn_ver} | Auto: ${m_bf_auto + f_bf_auto + m_ln_auto + f_ln_auto + m_dn_auto + f_dn_auto}",
                    data = mapOf("screen" to "viewcount")
                )
                logger.info("Snapshot notification sent to ${tokens.size} admins")
            } catch (e: Exception) {
                logger.error("Failed to send snapshot notification: ${e.message}", e)
            }
        }
    }

    @Scheduled(cron = "0 0 8 * * *", zone = "Asia/Kolkata")
    fun sendEveningReminder() {
        val tomorrow = LocalDate.now().plusDays(1)
        val dayOfWeek = tomorrow.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        logger.info("Sending Evening Reminder")

        val tokens = studentRepository.findAllPresentStudentTokens()
            .filterNotNull()
            .filter { it.isNotBlank() }
            
        if (tokens.isNotEmpty()) {
            try {
                fcmService.sendMulticastNotification(
                    tokens = tokens,
                    title = "Dinner Reminder",
                    body = "Verify your food status for tomorrow ($dayOfWeek).",
                    data = mapOf("screen" to "dailycount")
                )
                logger.info("Evening reminder sent to ${tokens.size} students")
            } catch (e: Exception) {
                logger.error("Failed to send evening reminder: ${e.message}", e)
            }
        }
    }

    @Scheduled(cron = "0 0 9 * * *", zone = "Asia/Kolkata")
    fun sendUnverifiedReminder() {
        logger.info("Sending Unverified Reminder (19:00)")
        sendReminderToUnverified()
    }

    @Scheduled(cron = "0 0 10 * * *", zone = "Asia/Kolkata")
    fun sendReminderToUnverified() {
        val tokens = studentRepository.findUnverifiedPresentTokens()
            .filterNotNull()
            .filter { it.isNotBlank() }
            
        if (tokens.isNotEmpty()) {
            try {
                fcmService.sendMulticastNotification(
                    tokens = tokens,
                    title = "Action Required",
                    body = "You haven't verified your food status for tomorrow. Please confirm now.",
                    data = mapOf("screen" to "dailycount")
                )
                logger.info("Unverified reminder sent to ${tokens.size} students")
            } catch (e: Exception) {
                logger.error("Failed to send unverified reminder: ${e.message}", e)
            }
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
                    title = "⚠️ $title",
                    body = body,
                    data = mapOf("severity" to "CRITICAL")
                )
            }
        } catch (e: Exception) {
            logger.error("Failed to alert admins: ${e.message}", e)
        }
    }
}
