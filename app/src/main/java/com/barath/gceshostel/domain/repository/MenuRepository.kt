package com.barath.gceshostel.domain.repository

import com.barath.common.dto.MenuRequest
import com.barath.common.dto.MenuResponse

interface MenuRepository {
    suspend fun createMenu(request: MenuRequest): Result<MenuResponse>
    suspend fun getTodayMenu(): Result<List<MenuResponse>>
    suspend fun getTomorrowMenu(): Result<List<MenuResponse>>
    suspend fun getMenuForDate(date: String): Result<List<MenuResponse>>
}
