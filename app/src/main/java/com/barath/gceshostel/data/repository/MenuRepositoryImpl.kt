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
        return try {
            val response = apiService.updateWeeklyMenu(request)
            if (response.success) {
                Result.success(MessageResponse(response.message ?: "Success", true))
            } else {
                Result.failure(Exception(response.message ?: "Unknown Error"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getWeeklyMenu(): Result<List<WeeklyMenuDto>> {
        return try {
            val needsUpdate = sessionManager.isMenuUpdateNeeded().firstOrNull() ?: true
            val cachedMenu = sessionManager.getWeeklyMenu().firstOrNull()

            if (!needsUpdate && !cachedMenu.isNullOrEmpty()) {
                return Result.success(cachedMenu)
            }

            val response = apiService.getWeeklyMenu()
            if (response.success && response.data != null) {
                sessionManager.saveWeeklyMenu(response.data!!)

                Result.success(response.data!!)
            } else {
                if (!cachedMenu.isNullOrEmpty()) {
                    Result.success(cachedMenu)
                } else {
                    Result.failure(Exception(response.message ?: "Failed to fetch menu"))
                }
            }
        } catch (e: Exception) {
            val cachedMenu = sessionManager.getWeeklyMenu().firstOrNull()
            if (!cachedMenu.isNullOrEmpty()) {
                Result.success(cachedMenu)
            } else {
                Result.failure(e)
            }
        }
    }

    override suspend fun getTodayMenu(): Result<List<MenuResponse>> {
        return try {
            val response = apiService.getTodayMenu()
            if (response.success && response.data != null) {
                Result.success(response.data!!)
            } else {
                Result.failure(Exception(response.message ?: "Failed to fetch menu"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getTomorrowMenu(): Result<List<MenuResponse>> {
        return try {
            val response = apiService.getTomorrowMenu()
            if (response.success && response.data != null) {
                Result.success(response.data!!)
            } else {
                Result.failure(Exception(response.message ?: "Failed to fetch menu"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getMenuForDate(date: String): Result<List<MenuResponse>> {
        return try {
            val response = apiService.getMenuForDate(date)
            if (response.success && response.data != null) {
                Result.success(response.data!!)
            } else {
                Result.failure(Exception(response.message ?: "Failed to fetch menu"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
