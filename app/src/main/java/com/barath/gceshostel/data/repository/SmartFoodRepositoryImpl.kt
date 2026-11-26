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
    private var cachedNextDayPlanDate: String? = null
    private var cachedTomorrowStats: com.barath.common.dto.DailyMessStatsDto? = null
    private var cachedTomorrowStatsDate: String? = null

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

    override suspend fun forceRefreshWeeklyPlan(userId: String): Result<WeeklyDietPlanRequest> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.getWeeklyPlan(userId)
            sessionManager.saveWeeklyPlan(response)
            response
        }.recoverCatching { e ->
            // If the network call fails, fall back to the local copy so offline users
            // aren't locked out of reviewing the meal they opted into.
            val cached = sessionManager.getWeeklyPlan().firstOrNull()
            cached ?: throw e
        }
    }

    override suspend fun getNextDayStatus(userId: String): Result<DailyStatusResponse> {
        // The plan target advances at noon (same rule the server uses), so a cached
        // status for yesterday's plan date is stale — never serve it across the boundary.
        val currentPlanDate = currentPlanDate()
        if (cachedNextDayStatus != null && cachedNextDayPlanDate == currentPlanDate) {
            return Result.success(cachedNextDayStatus!!)
        }

        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.getNextDayStatus(userId)
            cachedNextDayStatus = response
            cachedNextDayPlanDate = response.plan_date
            response
        }
    }

    override suspend fun updateNextDayStatus(request: DailyStatusRequest): Result<DailyStatusResponse> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.updateNextDayStatus(request)
            cachedNextDayStatus = response
            cachedNextDayPlanDate = response.plan_date
            response
        }
    }

    private fun currentPlanDate(): String {
        val now = java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Kolkata"))
        val isAfterNoon = now.hour >= 12
        return (if (isAfterNoon) now.toLocalDate().plusDays(2) else now.toLocalDate().plusDays(1)).toString()
    }

    override suspend fun getTomorrowStats(): Result<com.barath.common.dto.DailyMessStatsDto> {
        val planDate = currentPlanDate()
        if (cachedTomorrowStats != null && cachedTomorrowStatsDate == planDate) {
            return Result.success(cachedTomorrowStats!!)
        }

        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.getTomorrowStats()
            cachedTomorrowStats = response
            cachedTomorrowStatsDate = planDate
            response
        }
    }

    override suspend fun getFoodStatsForDate(date: String): Result<com.barath.common.dto.DailyMessStatsDto> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            apiService.getFoodStatsForDate(date)
        }
    }

    override suspend fun getWastage(date: String): Result<com.barath.common.dto.MessWastageDto> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            apiService.getWastage(date)
        }
    }

    override suspend fun saveWastage(request: com.barath.common.dto.MessWastageRequest): Result<com.barath.common.dto.MessWastageDto> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            apiService.saveWastage(request)
        }
    }

    override suspend fun clearCache() {
        cachedNextDayStatus = null
        cachedNextDayPlanDate = null
        cachedTomorrowStats = null
    }
}
