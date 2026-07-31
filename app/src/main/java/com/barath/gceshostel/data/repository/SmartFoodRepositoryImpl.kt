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


    private var cachedNextDayStatus: DailyStatusResponse? = null
    private var cachedTomorrowStats: com.barath.common.dto.DailyMessStatsDto? = null

    override suspend fun updateWeeklyPlan(request: WeeklyDietPlanRequest): Result<String> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.updateWeeklyPlan(request)

            sessionManager.saveWeeklyPlan(request)
            response
        }
    }

    override suspend fun getWeeklyPlan(userId: String): Result<WeeklyDietPlanRequest> {


        return com.barath.gceshostel.data.cloud.safeApiCall {

            val cached = sessionManager.getWeeklyPlan().firstOrNull()
            if (cached != null) {
                cached
            } else {

                val response = apiService.getWeeklyPlan(userId)

                sessionManager.saveWeeklyPlan(response)
                response
            }
        }.recoverCatching { e ->

            val cached = sessionManager.getWeeklyPlan().firstOrNull()
            cached ?: throw e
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
            cachedNextDayStatus = response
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

    override suspend fun getFoodStatsForDate(date: String): Result<com.barath.common.dto.DailyMessStatsDto> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            apiService.getFoodStatsForDate(date)
        }
    }

    override suspend fun clearCache() {
        cachedNextDayStatus = null
        cachedTomorrowStats = null
    }
}
