package com.barath.gceshostelserver.service

import com.barath.common.dto.MealTime
import com.barath.common.dto.MenuResponse
import com.barath.common.dto.WeeklyMenuDto
import com.barath.common.dto.WeeklyMenuUpdateRequest
import com.barath.gceshostelserver.data.entity.WeeklyMenuEntity
import com.barath.gceshostelserver.repository.WeeklyMenuRepository
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate

@Service
class MenuService(
    private val weeklyMenuRepository: WeeklyMenuRepository,
    private val menuTokenRepository: com.barath.gceshostelserver.repository.MenuTokenRepository,
    private val fcmService: FCMService
) {

    @Transactional(readOnly = true)
    fun getWeeklyMenu(): List<WeeklyMenuDto> {
        val entities = weeklyMenuRepository.findAll()

        val log = LoggerFactory.getLogger(MenuService::class.java)
        log.info("Entity", entities.toList())
        if (entities.isEmpty()) {
            return MealTime.entries.map {
                WeeklyMenuDto(it.name, "", "", "", "", "", "", "")
            }
        }

        return entities.map { entity ->
            val tokens = menuTokenRepository.findByMealTime(entity.mealTime).map { token ->
                com.barath.common.dto.TokenItemDTO(
                    id = token.id,
                    name = token.tokenName,
                    mealType = token.mealTime.name,
                    day = token.day
                )
            }

            WeeklyMenuDto(
                mealType = entity.mealTime.name,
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


        val entities = if (allMenus.isEmpty()) {
            MealTime.entries.map { WeeklyMenuEntity(it) }
        } else {
            allMenus
        }

        return entities.map { entity ->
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
                id = "${entity.mealTime}_$date",
                date = date.toString(),
                mealTime = entity.mealTime,
                items = if (itemsString.isBlank()) emptyList() else listOf(itemsString),
                specialItems = emptyList()
            )
        }
    }
}
