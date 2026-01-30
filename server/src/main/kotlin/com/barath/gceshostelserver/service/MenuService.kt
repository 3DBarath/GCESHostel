package com.barath.gceshostelserver.service

import com.barath.common.dto.MealType
import com.barath.common.dto.MenuResponse
import com.barath.common.dto.WeeklyMenuDto
import com.barath.common.dto.WeeklyMenuUpdateRequest
import com.barath.gceshostelserver.data.entity.MealTime
import com.barath.gceshostelserver.data.entity.WeeklyMenuEntity
import com.barath.gceshostelserver.repository.WeeklyMenuRepository
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.time.LocalDate

@Service
class MenuService(
    private val weeklyMenuRepository: WeeklyMenuRepository
) {

    fun getWeeklyMenu(): List<WeeklyMenuDto> {
        val entities = weeklyMenuRepository.findAll()
        // If empty, return default empty template for 3 meal types
        val log = LoggerFactory.getLogger(MenuService::class.java)
        log.info("Entity", entities.toList())
        if (entities.isEmpty()) {
            return MealTime.entries.map {
                WeeklyMenuDto(it.name, "", "", "", "", "", "", "")
            }
        }

        return entities.map {
            WeeklyMenuDto(
                mealType = it.mealTime.name,
                mon = it.monday,
                tue = it.tuesday,
                wed = it.wednesday,
                thu = it.thursday,
                fri = it.friday,
                sat = it.saturday,
                sun = it.sunday
            )
        }
    }

    fun updateWeeklyMenu(request: WeeklyMenuUpdateRequest): String {
        request.updates.forEach { dto ->
            // Convert String mealType to Enum
            val mealTimeEntry = try {
                MealTime.valueOf(dto.mealType)
            } catch (e: Exception) {
                return@forEach // Skip invalid types
            }

            // Find or Default
            val entity = weeklyMenuRepository.findById(mealTimeEntry).orElse(WeeklyMenuEntity(mealTimeEntry))

            // Update columns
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
        }
        return "Menu Updated Successfully"
    }

    fun getMenuForDate(date: LocalDate): List<MenuResponse> {
        val dayOfWeek = date.dayOfWeek.name // MONDAY, TUESDAY...
        val allMenus = weeklyMenuRepository.findAll()

        // Ensure we have 3 rows if empty (lazy init or just return empty)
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

            // Convert MealTime to common MealType
            val type = try {
                MealType.valueOf(entity.mealTime.name)
            } catch (e: Exception) {
                MealType.BREAKFAST // Fallback
            }

            MenuResponse(
                id = "${entity.mealTime}_$date",
                date = date.toString(),
                mealType = type,
                items = if (itemsString.isBlank()) emptyList() else listOf(itemsString),
                specialItems = emptyList()
            )
        }
    }
}
