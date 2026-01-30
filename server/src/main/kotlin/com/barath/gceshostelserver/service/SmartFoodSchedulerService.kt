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
    private val dailyMessStatsRepository: DailyMessStatsRepository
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

        val stats = DailyMessStatsEntity(
            date = nextDayDate,
            total_bf = bfCount,
            total_ln = lnCount,
            total_dn = dnCount
        )

        dailyMessStatsRepository.save(stats)
    }
}
