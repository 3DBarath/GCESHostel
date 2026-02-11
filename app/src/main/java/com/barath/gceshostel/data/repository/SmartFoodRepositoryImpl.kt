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

    // In-memory cache
    private var cachedNextDayStatus: DailyStatusResponse? = null
    private var cachedTomorrowStats: com.barath.common.dto.DailyMessStatsDto? = null

    override suspend fun updateWeeklyPlan(request: WeeklyDietPlanRequest): Result<String> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.updateWeeklyPlan(request)
            // Optimistic Update: Save to cache immediately if API call succeeds
            sessionManager.saveWeeklyPlan(request)
            response
        }
    }

    override suspend fun getWeeklyPlan(userId: String): Result<WeeklyDietPlanRequest> {
        // Complex logic: Check cache -> Network -> Save Cache -> Fallback Cache
        // valid implementation is to try network (safeApiCall) and if it fails, check cache.
        // OR check cache first.
        // Original code: Check cache -> If null -> Network.
        
        // Let's preserve logic:
        return com.barath.gceshostel.data.cloud.safeApiCall {
             // 1. Check Cache
            val cached = sessionManager.getWeeklyPlan().firstOrNull()
            if (cached != null) {
                cached
            } else {
                // 2. Network Call
                val response = apiService.getWeeklyPlan(userId)
                // 3. Save to Cache
                sessionManager.saveWeeklyPlan(response)
                response
            }
        }.recoverCatching { e ->
             // Fallback to cache on error
            val cached = sessionManager.getWeeklyPlan().firstOrNull()
            if (cached != null) {
                cached
            } else {
                throw e
            }
        }
    }

    override suspend fun getNextDayStatus(userId: String): Result<DailyStatusResponse> {
        if (cachedNextDayStatus != null) return Result.success(cachedNextDayStatus!!)

        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.getNextDayStatus(userId)
            cachedNextDayStatus = response
            response
        }
    }

    override suspend fun updateNextDayStatus(request: DailyStatusRequest): Result<DailyStatusResponse> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.updateNextDayStatus(request)
            cachedNextDayStatus = response // Update cache with new status
            response
        }
    }

    override suspend fun getTomorrowStats(): Result<com.barath.common.dto.DailyMessStatsDto> {
        if (cachedTomorrowStats != null) return Result.success(cachedTomorrowStats!!)

        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.getTomorrowStats()
            cachedTomorrowStats = response
            response
        }
    }

    override fun clearCache() {
        cachedNextDayStatus = null
        cachedTomorrowStats = null
    }
}
