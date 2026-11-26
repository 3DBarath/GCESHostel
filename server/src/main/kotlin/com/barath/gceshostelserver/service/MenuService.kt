package com.barath.gceshostelserver.service

import com.barath.common.dto.MealTime
import com.barath.common.dto.MenuResponse
import com.barath.common.dto.WeeklyMenuDto
import com.barath.common.dto.WeeklyMenuUpdateRequest
import com.barath.gceshostelserver.data.entity.SystemSettingsEntity
import com.barath.gceshostelserver.data.entity.WeeklyMenuEntity
import com.barath.gceshostelserver.repository.WeeklyMenuRepository
import com.barath.gceshostelserver.util.TokenLockUtil
import org.slf4j.LoggerFactory
import org.springframework.cache.annotation.CacheEvict
import org.springframework.cache.annotation.Cacheable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.DayOfWeek
import java.time.LocalDate

@Service
class MenuService(
    private val weeklyMenuRepository: WeeklyMenuRepository,
    private val menuTokenRepository: com.barath.gceshostelserver.repository.MenuTokenRepository,
    private val fcmService: FCMService,
    private val jdbcTemplate: org.springframework.jdbc.core.JdbcTemplate,
    private val systemSettingsRepository: com.barath.gceshostelserver.repository.SystemSettingsRepository,
    private val afterCommitExecutor: com.barath.gceshostelserver.util.AfterCommitExecutor
) {
    private val logger = org.slf4j.LoggerFactory.getLogger(MenuService::class.java)

    @Cacheable("menu")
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
                    isLocked = TokenLockUtil.isTokenLocked(token),
                    closingDay = token.closingDay,
                    closingTime = token.closingTime?.toString()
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

    @CacheEvict(value = ["menu"], allEntries = true)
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

        afterCommitExecutor.execute {
            fcmService.sendTopicNotification(
                topic = "menu_updates",
                title = "Fresh Menu Arrived! \uD83C\uDF7D\uFE0F",
                body = "The weekly menu has been updated. Check it out!"
            )
        }

        return "Menu Updated Successfully"
    }

    private fun syncTokensForDay(text: String, day: String, mealTime: MealTime) {        val regex = Regex("\\$(\\w+)\\$")
        val foundTokens = regex.findAll(text).map { it.groupValues[1] }.toList()

        // Archive active tokens before updating/deleting them, if the day is today
        archiveActiveTokensIfToday(day)

        if (foundTokens.isEmpty()) {
            // All tokens removed — delete all active-student references first (FK), then all menu_tokens
            val deleteAllActiveSql = """
                DELETE FROM student_active_tokens
                WHERE token_id IN (SELECT id FROM menu_tokens WHERE day = ? AND meal_time = ?)
            """.trimIndent()
            jdbcTemplate.update(deleteAllActiveSql, day, mealTime.name)

            val deleteAllSql = """
                DELETE FROM menu_tokens
                WHERE day = ? AND meal_time = ?
            """.trimIndent()
            jdbcTemplate.update(deleteAllSql, day, mealTime.name)
            return
        }

        // Only remove active-student references for tokens being deleted (not in foundTokens)
        val placeholders = foundTokens.joinToString(",") { "?" }
        val deleteStaleActiveSql = """
            DELETE FROM student_active_tokens
            WHERE token_id IN (
                SELECT id FROM menu_tokens
                WHERE day = ? AND meal_time = ? AND token_name NOT IN ($placeholders)
            )
        """.trimIndent()
        val params = mutableListOf<Any>(day, mealTime.name)
        params.addAll(foundTokens)
        jdbcTemplate.update(deleteStaleActiveSql, *params.toTypedArray())

        // Delete tokens NOT in the new foundTokens list using native SQL
        // This avoids Hibernate cascading issues
        val deleteNotInSql = """
            DELETE FROM menu_tokens
            WHERE day = ? AND meal_time = ? AND token_name NOT IN ($placeholders)
        """.trimIndent()
        jdbcTemplate.update(deleteNotInSql, *params.toTypedArray())

        // Insert new tokens that don't exist
        foundTokens.forEach { tokenName ->
            val existing = menuTokenRepository.findByDayAndMealTimeAndTokenName(day, mealTime, tokenName)
            if (existing == null) {
                menuTokenRepository.save(
                    com.barath.gceshostelserver.data.entity.MenuTokenEntity(
                        tokenName = tokenName,
                        day = day,
                        mealTime = mealTime,
                        closingDay = defaultClosingDay(day),
                        closingTime = java.time.LocalTime.of(18, 0)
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

    private fun defaultClosingDay(mealDay: String): String {
        val day = try {
            DayOfWeek.valueOf(mealDay.uppercase())
        } catch (e: IllegalArgumentException) {
            return mealDay
        }
        // closing day = 2 days before the meal day
        return day.minus(2).name
    }

    private fun archiveActiveTokensIfToday(day: String) {
        val today = LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"))
        val dayOfWeek = today.dayOfWeek.name

        if (day.equals(dayOfWeek, ignoreCase = true)) {
            logger.info("Admin is editing today's ($day) menu. Archiving active tokens before change.")

            // Archive today's active selections to token history (atomic PG function)
            val archivedCount = jdbcTemplate.queryForObject(
                "SELECT * FROM archive_active_tokens_for_day(?, ?)",
                Int::class.java,
                today,
                day
            ) ?: 0
            logger.info("Archived $archivedCount active tokens for $day")

            // Note: Active token references are now deleted in syncTokensForDay() before menu_tokens are deleted
        }
    }
}
