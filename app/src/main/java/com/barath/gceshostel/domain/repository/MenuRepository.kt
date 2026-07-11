package com.barath.gceshostel.domain.repository

import com.barath.common.dto.MenuResponse
import com.barath.common.dto.MessageResponse
import com.barath.common.dto.WeeklyMenuDto
import com.barath.common.dto.WeeklyMenuUpdateRequest

interface MenuRepository {
    suspend fun updateWeeklyMenu(request: WeeklyMenuUpdateRequest): Result<MessageResponse>
    suspend fun getWeeklyMenu(): Result<List<WeeklyMenuDto>>
    suspend fun getTodayMenu(): Result<List<MenuResponse>>
    suspend fun getTomorrowMenu(): Result<List<MenuResponse>>
    suspend fun getMenuForDate(date: String): Result<List<MenuResponse>>
    suspend fun clearCache()
}
