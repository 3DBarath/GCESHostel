package com.barath.gceshostel.data.usecase

import com.barath.common.dto.MealType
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
                // Map the specific day's content from the DTO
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
                    MealType.valueOf(dto.mealType)
                } catch (e: Exception) {
                    MealType.BREAKFAST
                }

                MenuResponse(
                    id = "${dto.mealType}_$dayOfWeek",
                    date = LocalDate.now().toString(), // Approximate, as we just need the day items
                    mealType = type,
                    items = listOf(items),
                    specialItems = emptyList()
                )
            }
        }
    }
}
