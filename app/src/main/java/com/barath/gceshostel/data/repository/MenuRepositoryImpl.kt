package com.barath.gceshostel.data.repository

import android.util.Log
import com.barath.common.dto.MenuResponse
import com.barath.common.dto.MessageResponse
import com.barath.common.dto.WeeklyMenuDto
import com.barath.common.dto.WeeklyMenuUpdateRequest
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.domain.repository.MenuRepository
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

class MenuRepositoryImpl @Inject constructor(
    private val apiService: ApiService,
    private val sessionManager: com.barath.gceshostel.data.local.SessionManager
) : MenuRepository {

    private val mutex = Mutex()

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
        return mutex.withLock {
            com.barath.gceshostel.data.cloud.safeApiCall {
                val needsUpdate = sessionManager.isMenuUpdateNeeded().firstOrNull() ?: true
                val cachedMenu = sessionManager.getWeeklyMenu().firstOrNull()
                val localVersion = sessionManager.getLocalMenuVersion()

                // Check server version first (lightweight) to decide if cache is stale
                var shouldFetch = needsUpdate || cachedMenu.isNullOrEmpty()
                if (!shouldFetch) {
                    try {
                        val versionResponse = apiService.getMenuVersion()
                        val serverVersion = versionResponse.menuVersion ?: -1
                        if (serverVersion > localVersion) {
                            shouldFetch = true
                        }
                    } catch (_: Exception) {
                        // If version check fails, fall back to existing needsUpdate logic
                    }
                }

                if (!shouldFetch) {
                    cachedMenu!!
                } else {
                    val response = apiService.getWeeklyMenu()
                    if (response.success && response.data != null) {
                        sessionManager.saveWeeklyMenu(response.data!!, response.menuVersion ?: localVersion)
                        response.data!!
                    } else {
                        if (!cachedMenu.isNullOrEmpty()) {
                            Log.w("MenuRepo", "Server returned failure, serving stale cache: ${response.message}")
                            cachedMenu
                        } else {
                            throw Exception(response.message ?: "Failed to fetch menu")
                        }
                    }
                }
            }
        }
    }

    override suspend fun getTodayMenu(): Result<List<MenuResponse>> {
        val today = java.time.LocalDate.now()
        val needsUpdate = sessionManager.isMenuUpdateNeeded().firstOrNull() ?: true
        val fetchedAt = sessionManager.getWeeklyMenuFetchedAt()
        val cachedWeekly = sessionManager.getWeeklyMenu().firstOrNull()
        
        if (!needsUpdate && isDateInCachedWeek(today, fetchedAt)) {
            val cachedToday = cachedWeekly?.let { mapWeeklyToResponse(it, today) }
            if (cachedToday != null) return Result.success(cachedToday)
        }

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
        val tomorrow = java.time.LocalDate.now().plusDays(1)
        val needsUpdate = sessionManager.isMenuUpdateNeeded().firstOrNull() ?: true
        val fetchedAt = sessionManager.getWeeklyMenuFetchedAt()
        val cachedWeekly = sessionManager.getWeeklyMenu().firstOrNull()
        
        if (!needsUpdate && isDateInCachedWeek(tomorrow, fetchedAt)) {
            val cachedTomorrow = cachedWeekly?.let { mapWeeklyToResponse(it, tomorrow) }
            if (cachedTomorrow != null) return Result.success(cachedTomorrow)
        }

        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.getTomorrowMenu()
            if (response.success && response.data != null) {
                response.data!!
            } else {
                throw Exception(response.message ?: "Failed to fetch menu")
            }
        }
    }

    private fun isDateInCachedWeek(requestedDate: java.time.LocalDate, fetchedAt: Long): Boolean {
        if (fetchedAt == 0L) return false
        val fetchedDate = java.time.Instant.ofEpochMilli(fetchedAt)
            .atZone(java.time.ZoneId.systemDefault())
            .toLocalDate()
        
        // Use ISO week definition (Monday start) to avoid locale-dependent behavior
        val weekFields = java.time.temporal.WeekFields.ISO
        val startOfRequested = requestedDate.with(weekFields.dayOfWeek(), 1L)
        val startOfFetched = fetchedDate.with(weekFields.dayOfWeek(), 1L)
        
        return startOfRequested == startOfFetched
    }

    private fun mapWeeklyToResponse(weekly: List<WeeklyMenuDto>, date: java.time.LocalDate): List<MenuResponse>? {
        val dayKey = date.dayOfWeek.name.lowercase().take(3) // "monday" -> "mon"
        
        val mappedList = weekly.mapNotNull { dto ->
            val content = when (dayKey) {
                "mon" -> dto.mon
                "tue" -> dto.tue
                "wed" -> dto.wed
                "thu" -> dto.thu
                "fri" -> dto.fri
                "sat" -> dto.sat
                "sun" -> dto.sun
                else -> null
            }
            
            if (content.isNullOrBlank() || content == "Not Set") {
                null
            } else {
                try {
                    MenuResponse(
                        id = "",
                        date = date.toString(),
                        mealTime = com.barath.common.dto.MealTime.valueOf(dto.mealType),
                        items = content.split(",", "\n").map { it.trim() }.filter { it.isNotBlank() }
                    )
                } catch (e: Exception) {
                    null // If mealType doesn't match enum or other fields fail
                }
            }
        }
        
        return if (mappedList.isEmpty()) null else mappedList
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

    override suspend fun clearCache() {
        sessionManager.clearMenuCache()
    }
}
