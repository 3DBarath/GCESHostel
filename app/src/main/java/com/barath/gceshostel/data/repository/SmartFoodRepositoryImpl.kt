package com.barath.gceshostel.data.repository

import com.barath.common.dto.DailyStatusRequest
import com.barath.common.dto.DailyStatusResponse
import com.barath.common.dto.WeeklyDietPlanRequest
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.domain.repository.SmartFoodRepository
import kotlinx.coroutines.flow.firstOrNull
import javax.inject.Inject

class SmartFoodRepositoryImpl @Inject constructor(
    private val apiService: ApiService,
    private val sessionManager: com.barath.gceshostel.data.local.SessionManager
) : SmartFoodRepository {

    override suspend fun updateWeeklyPlan(request: WeeklyDietPlanRequest): Result<String> {
        return try {
            val response = apiService.updateWeeklyPlan(request)
            // Optimistic Update: Save to cache immediately if API call succeeds
            sessionManager.saveWeeklyPlan(request)
            Result.success(response)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getWeeklyPlan(userId: String): Result<WeeklyDietPlanRequest> {
        try {
            // 1. Check Cache
            val cached = sessionManager.getWeeklyPlan().firstOrNull()
            if (cached != null) {
                return Result.success(cached)
            }

            // 2. Network Call
            val response = apiService.getWeeklyPlan(userId)
            // 3. Save to Cache
            sessionManager.saveWeeklyPlan(response)
            return Result.success(response)
        } catch (e: Exception) {
            // Fallback to cache on error
            val cached = sessionManager.getWeeklyPlan().firstOrNull()
            return if (cached != null) {
                Result.success(cached)
            } else {
                Result.failure(e)
            }
        }
    }

    override suspend fun getNextDayStatus(userId: String): Result<DailyStatusResponse> {
        return try {
            val response = apiService.getNextDayStatus(userId)
            Result.success(response)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateNextDayStatus(request: DailyStatusRequest): Result<DailyStatusResponse> {
        return try {
            val response = apiService.updateNextDayStatus(request)
            Result.success(response)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getTomorrowStats(): Result<com.barath.common.dto.DailyMessStatsDto> {
        return try {
            val response = apiService.getTomorrowStats()
            Result.success(response)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
