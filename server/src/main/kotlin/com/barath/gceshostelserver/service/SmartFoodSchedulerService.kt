package com.barath.gceshostelserver.service

import com.barath.gceshostelserver.data.entity.DailyMessStatsEntity
import com.barath.gceshostelserver.repository.DailyMessStatsRepository
import com.barath.gceshostelserver.repository.StudentDailyStatusRepository
import jakarta.transaction.Transactional
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import java.time.DayOfWeek
import java.time.LocalDate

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
    @Scheduled(cron = "0 0 0 * * *")
    @Transactional
    fun resetDailyStatus() {
        val today = LocalDate.now().dayOfWeek
        // Logic: specific time is start of 'today'. We prepare for 'tomorrow'.
        // e.g. Mon 00:00 -> Today is Mon. Next day is Tue. Apply Tue Plan.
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

        // Reset verified status for everyone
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
    @Scheduled(cron = "0 0 21 * * *")
    fun takeSnapshot() {
        val nextDayDate = LocalDate.now().plusDays(1)
        logger.info("Taking Snapshot for $nextDayDate")

        val bfCount = studentDailyStatusRepository.countNextDayBreakfast()
        val lnCount = studentDailyStatusRepository.countNextDayLunch()
        val dnCount = studentDailyStatusRepository.countNextDayDinner()

        val bfStats = studentDailyStatusRepository.countNextDayBreakfastByGender()
        val lnStats = studentDailyStatusRepository.countNextDayLunchByGender()
        val dnStats = studentDailyStatusRepository.countNextDayDinnerByGender()
        val unverified = studentDailyStatusRepository.countUnverified()

        fun getCount(stats: List<Array<Any>>, gender: String): Int {
            return stats.find { it[0].toString().equals(gender, ignoreCase = true) }
                ?.get(1).toString().toIntOrNull() ?: 0
        }

        val stats = DailyMessStatsEntity(
            date = nextDayDate,
            total_bf = bfCount,
            total_ln = lnCount,
            total_dn = dnCount,
            male_bf = getCount(bfStats, "MALE"),
            female_bf = getCount(bfStats, "FEMALE"),
            male_ln = getCount(lnStats, "MALE"),
            female_ln = getCount(lnStats, "FEMALE"),
            male_dn = getCount(dnStats, "MALE"),
            female_dn = getCount(dnStats, "FEMALE"),
            total_unverified = unverified.toInt()
        )

        dailyMessStatsRepository.save(stats)
        val tokens = studentRepository.findAllAdminTokens()
        if (tokens.isNotEmpty()) {
            fcmService.sendMulticastNotification(
                tokens = tokens,
                title = "Food Count",
                body = "Student entered count for tomorrow food",
                data = mapOf("screen" to "viewcount")
            )
        }
    }

    @Scheduled(cron = "0 0 18 * * *", zone = "Asia/Kolkata")
    fun sendFirstReminder() {
        logger.info("Sending 6 PM Daily Reminder (First Blast)")
        val tokens = studentRepository.findAllStudentTokens()
        if (tokens.isNotEmpty()) {
            fcmService.sendMulticastNotification(
                tokens = tokens,
                title = "Planning for Tomorrow?",
                body = "Tap to confirm your meal status for tomorrow.",
                data = mapOf("screen" to "count")
            )
        }
    }

    // 2. The Nudge (7 PM) - To Unverified Only
    @Scheduled(cron = "0 0 19 * * *", zone = "Asia/Kolkata")
    fun sendSecondReminder() {
        logger.info("Sending 7 PM Daily Reminder (The Nudge)")
        val tokens = studentRepository.findUnverifiedTokens()
        if (tokens.isNotEmpty()) {
            fcmService.sendMulticastNotification(
                tokens = tokens,
                title = "Reminder: Meal Plan",
                body = "You haven't confirmed tomorrow's meals yet.",
                data = mapOf("screen" to "daily_count")
            )
        }
    }

    // 3. Final Warning (8 PM) - To Unverified Only
    @Scheduled(cron = "0 0 20 * * *", zone = "Asia/Kolkata")
    fun sendFinalReminder() {
        logger.info("Sending 8 PM Daily Reminder (Final Call)")
        val tokens = studentRepository.findUnverifiedTokens()
        if (tokens.isNotEmpty()) {
            fcmService.sendMulticastNotification(
                tokens = tokens,
                title = "Last Call!",
                body = "Kitchen closes soon. Please confirm status now.",
                data = mapOf("screen" to "daily_count")
            )
        }
    }
}
