package com.barath.gceshostel.domain.usecase

import com.barath.common.dto.MealTime
import com.barath.common.dto.MenuResponse
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject

class GetMenuForDayUseCase @Inject constructor(
    private val getWeeklyMenuUseCase: GetWeeklyMenuUseCase
) {
    operator fun invoke(dayOfWeek: String): Flow<List<MenuResponse>> {
        return getWeeklyMenuUseCase().map { weeklyMenu ->
            weeklyMenu.mapNotNull { dto ->

                val items = when (dayOfWeek.uppercase()) {
                    "MONDAY" -> dto.mon
                    "TUESDAY" -> dto.tue
                    "WEDNESDAY" -> dto.wed
                    "THURSDAY" -> dto.thu
                    "FRIDAY" -> dto.fri
                    "SATURDAY" -> dto.sat
                    "SUNDAY" -> dto.sun
                    else -> null
                }

                if (items.isNullOrBlank()) return@mapNotNull null

                val type = try {
                    MealTime.valueOf(dto.mealType)
                } catch (e: Exception) {
                    MealTime.BREAKFAST
                }

                MenuResponse(
                    id = "${dto.mealType}_$dayOfWeek",
                    date = LocalDate.now().toString(),
                    mealTime = type,
                    items = listOf(items),
                    specialItems = emptyList()
                )
            }
        }
    }
}
