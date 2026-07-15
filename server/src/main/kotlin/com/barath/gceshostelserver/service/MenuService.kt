package com.barath.gceshostelserver.service

import com.barath.common.dto.MealTime
import com.barath.common.dto.MenuResponse
import com.barath.common.dto.WeeklyMenuDto
import com.barath.common.dto.WeeklyMenuUpdateRequest
import com.barath.gceshostelserver.data.entity.SystemSettingsEntity
import com.barath.gceshostelserver.data.entity.WeeklyMenuEntity
import com.barath.gceshostelserver.repository.WeeklyMenuRepository
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

@Service
class MenuService(
    private val weeklyMenuRepository: WeeklyMenuRepository,
    private val menuTokenRepository: com.barath.gceshostelserver.repository.MenuTokenRepository,
    private val fcmService: FCMService,
    private val jdbcTemplate: org.springframework.jdbc.core.JdbcTemplate,
    private val systemSettingsRepository: com.barath.gceshostelserver.repository.SystemSettingsRepository
) {
    private val logger = org.slf4j.LoggerFactory.getLogger(MenuService::class.java)

    private fun getTokenLockDays(): Int {
        return systemSettingsRepository.findById("GLOBAL")
            .orElse(SystemSettingsEntity())
            .tokenLockDay
    }

    private fun getNextDateForDay(dayOfWeek: DayOfWeek): LocalDate {
        val today = LocalDate.now(ZoneId.of("Asia/Kolkata"))
        var daysUntil = dayOfWeek.value - today.dayOfWeek.value
        if (daysUntil < 0) {
            daysUntil += 7
        }
        return today.plusDays(daysUntil.toLong())
    }

    private fun isTokenLocked(tokenDay: String): Boolean {
        val lockDays = getTokenLockDays()
        val dayOfWeek = try {
            DayOfWeek.valueOf(tokenDay)
        } catch (e: IllegalArgumentException) {
            return false
        }
        val nextDate = getNextDateForDay(dayOfWeek)
        val today = LocalDate.now(ZoneId.of("Asia/Kolkata"))
        val daysUntil = ChronoUnit.DAYS.between(today, nextDate)
        return daysUntil < lockDays
    }

    @Transactional(readOnly = true)
    fun getWeeklyMenu(): List<WeeklyMenuDto> {
        val entities = weeklyMenuRepository.findAll()
        val entityMap = entities.associateBy { it.mealTime }

        val allTokensGrouped = menuTokenRepository.findAll().groupBy { it.mealTime }

        return MealTime.entries.map { mealTime ->
            val entity = entityMap[mealTime] ?: WeeklyMenuEntity(mealTime)
            val tokens = allTokensGrouped[mealTime].orEmpty().map { token ->
                com.barath.common.dto.TokenItemDTO(
                    id = token.id,
                    name = token.tokenName,
                    mealType = token.mealTime.name,
                    day = token.day,
                    isHalted = token.isHalted,
                    isLocked = isTokenLocked(token.day)
                )
            }

            WeeklyMenuDto(
                mealType = mealTime.name,
                mon = entity.monday,
                tue = entity.tuesday,
                wed = entity.wednesday,
                thu = entity.thursday,
                fri = entity.friday,
                sat = entity.saturday,
                sun = entity.sunday,
                tokens = tokens
            )
        }
    }

    @Transactional
    fun updateWeeklyMenu(request: WeeklyMenuUpdateRequest): String {
        request.updates.forEach { dto ->

            val mealTimeEntry = try {
                MealTime.valueOf(dto.mealType)
            } catch (e: Exception) {
                return@forEach
            }


            val entity = weeklyMenuRepository.findById(mealTimeEntry).orElse(WeeklyMenuEntity(mealTimeEntry))


            entity.apply {
                monday = dto.mon
                tuesday = dto.tue
                wednesday = dto.wed
                thursday = dto.thu
                friday = dto.fri
                saturday = dto.sat
                sunday = dto.sun
            }
            weeklyMenuRepository.save(entity)


            syncTokensForDay(dto.mon, "MONDAY", mealTimeEntry)
            syncTokensForDay(dto.tue, "TUESDAY", mealTimeEntry)
            syncTokensForDay(dto.wed, "WEDNESDAY", mealTimeEntry)
            syncTokensForDay(dto.thu, "THURSDAY", mealTimeEntry)
            syncTokensForDay(dto.fri, "FRIDAY", mealTimeEntry)
            syncTokensForDay(dto.sat, "SATURDAY", mealTimeEntry)
            syncTokensForDay(dto.sun, "SUNDAY", mealTimeEntry)
        }


        // Increment menu version in system settings
        val settings = systemSettingsRepository.findById("GLOBAL")
            .orElse(SystemSettingsEntity())
        settings.menuVersion = settings.menuVersion + 1
        settings.tokenVersion = settings.tokenVersion + 1
        systemSettingsRepository.save(settings)

        fcmService.sendTopicNotification(
            topic = "menu_updates",
            title = "Fresh Menu Arrived! \uD83C\uDF7D\uFE0F",
            body = "The weekly menu has been updated. Check it out!"
        )

        return "Menu Updated Successfully"
    }

    private fun syncTokensForDay(text: String, day: String, mealTime: MealTime) {
        val regex = Regex("\\$(\\w+)\\$")
        val foundTokens = regex.findAll(text).map { it.groupValues[1] }.toList()

        // Archive active tokens before updating/deleting them, if the day is today
        archiveActiveTokensIfToday(day)

        if (foundTokens.isEmpty()) {

            menuTokenRepository.deleteByDayAndMealTime(day, mealTime)
            return
        }


        menuTokenRepository.deleteByDayAndMealTimeAndTokenNameNotIn(day, mealTime, foundTokens)


        foundTokens.forEach { tokenName ->
            val existing = menuTokenRepository.findByDayAndMealTimeAndTokenName(day, mealTime, tokenName)
            if (existing == null) {
                menuTokenRepository.save(
                    com.barath.gceshostelserver.data.entity.MenuTokenEntity(
                        tokenName = tokenName,
                        day = day,
                        mealTime = mealTime
                    )
                )
            }
        }
    }

    fun getMenuForDate(date: LocalDate): List<MenuResponse> {
        val dayOfWeek = date.dayOfWeek.name
        val allMenus = weeklyMenuRepository.findAll()
        val menuMap = allMenus.associateBy { it.mealTime }

        return MealTime.entries.map { mealTime ->
            val entity = menuMap[mealTime] ?: WeeklyMenuEntity(mealTime)
            val itemsString = when (dayOfWeek) {
                "MONDAY" -> entity.monday
                "TUESDAY" -> entity.tuesday
                "WEDNESDAY" -> entity.wednesday
                "THURSDAY" -> entity.thursday
                "FRIDAY" -> entity.friday
                "SATURDAY" -> entity.saturday
                "SUNDAY" -> entity.sunday
                else -> ""
            }

            MenuResponse(
                id = "${mealTime}_$date",
                date = date.toString(),
                mealTime = mealTime,
                items = if (itemsString.isBlank()) emptyList() else listOf(itemsString),
                specialItems = emptyList()
            )
        }
    }

    private fun archiveActiveTokensIfToday(day: String) {
        val today = LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"))
        val dayOfWeek = today.dayOfWeek.name

        if (day.equals(dayOfWeek, ignoreCase = true)) {
            logger.info("Admin is editing today's ($day) menu. Archiving active tokens before change.")

            // 1. Archive today's active selections to token history
            val archiveSql = """
                INSERT INTO student_token_history (student_id, date, meal_time, token_id, token_name)
                SELECT sat.student_id, ?, mt.meal_time, mt.id, mt.token_name
                FROM student_active_tokens sat
                JOIN menu_tokens mt ON sat.token_id = mt.id
                WHERE mt.day = ?
                  AND NOT EXISTS (
                      SELECT 1 FROM student_token_history h
                      WHERE h.student_id = sat.student_id
                        AND h.date = ?
                        AND h.token_id = mt.id
                  )
            """.trimIndent()
            jdbcTemplate.update(archiveSql, today, day, today)

            // 2. Delete the archived active tokens so menu_tokens can be safely updated/deleted
            //    without foreign key constraint violations.
            val deleteActiveSql = """
                DELETE FROM student_active_tokens
                WHERE token_id IN (SELECT id FROM menu_tokens WHERE day = ?)
            """.trimIndent()
            jdbcTemplate.update(deleteActiveSql, day)
        }
    }
}
