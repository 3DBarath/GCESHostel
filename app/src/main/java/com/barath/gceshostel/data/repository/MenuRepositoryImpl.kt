package com.barath.gceshostel.data.repository

import com.barath.common.dto.MenuResponse
import com.barath.common.dto.MessageResponse
import com.barath.common.dto.WeeklyMenuDto
import com.barath.common.dto.WeeklyMenuUpdateRequest
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.domain.repository.MenuRepository
import kotlinx.coroutines.flow.firstOrNull
import javax.inject.Inject

class MenuRepositoryImpl @Inject constructor(
    private val apiService: ApiService,
    private val sessionManager: com.barath.gceshostel.data.local.SessionManager
) : MenuRepository {

    override suspend fun updateWeeklyMenu(request: WeeklyMenuUpdateRequest): Result<MessageResponse> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.updateWeeklyMenu(request)
            if (response.success) {
                MessageResponse(response.message ?: "Success", true)
            } else {
                throw Exception(response.message ?: "Unknown Error")
            }
        }
    }

    override suspend fun getWeeklyMenu(): Result<List<WeeklyMenuDto>> {
        // Complex logic with cache: safeApiCall normally wraps single call.
        // But we can wrap the whole logic or just the network part.
        // If we wrap whole logic, we catch exceptions from DB too, which is good.
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val needsUpdate = sessionManager.isMenuUpdateNeeded().firstOrNull() ?: true
            val cachedMenu = sessionManager.getWeeklyMenu().firstOrNull()

            if (!needsUpdate && !cachedMenu.isNullOrEmpty()) {
                cachedMenu
            } else {
                val response = apiService.getWeeklyMenu()
                if (response.success && response.data != null) {
                    sessionManager.saveWeeklyMenu(response.data!!)
                    response.data!!
                } else {
                    if (!cachedMenu.isNullOrEmpty()) {
                        cachedMenu
                    } else {
                        throw Exception(response.message ?: "Failed to fetch menu")
                    }
                }
            }
        }
    }

    override suspend fun getTodayMenu(): Result<List<MenuResponse>> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.getTodayMenu()
            if (response.success && response.data != null) {
                response.data!!
            } else {
                throw Exception(response.message ?: "Failed to fetch menu")
            }
        }
    }

    override suspend fun getTomorrowMenu(): Result<List<MenuResponse>> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.getTomorrowMenu()
            if (response.success && response.data != null) {
                response.data!!
            } else {
                throw Exception(response.message ?: "Failed to fetch menu")
            }
        }
    }

    override suspend fun getMenuForDate(date: String): Result<List<MenuResponse>> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.getMenuForDate(date)
            if (response.success && response.data != null) {
                response.data!!
            } else {
                throw Exception(response.message ?: "Failed to fetch menu")
            }
        }
    }

    override fun clearCache() {
        // No in-memory cache to clear; relies on SessionManager
    }
}
