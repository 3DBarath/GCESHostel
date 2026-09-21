package com.barath.gceshostel.domain.repository

import com.barath.common.dto.DailyStatusRequest
import com.barath.common.dto.DailyStatusResponse
import com.barath.common.dto.WeeklyDietPlanRequest

interface SmartFoodRepository {
    suspend fun updateWeeklyPlan(request: WeeklyDietPlanRequest): Result<String>
    suspend fun getWeeklyPlan(userId: String): Result<WeeklyDietPlanRequest>

    /** Always fetch the weekly plan from the server and refresh the local copy, so meal\
     *  eligibility is computed against the user's current opt-ins rather than a missing/stale cache. */
    suspend fun forceRefreshWeeklyPlan(userId: String): Result<WeeklyDietPlanRequest>
    suspend fun getNextDayStatus(userId: String): Result<DailyStatusResponse>
    suspend fun updateNextDayStatus(request: DailyStatusRequest): Result<DailyStatusResponse>
    suspend fun getTomorrowStats(): Result<com.barath.common.dto.DailyMessStatsDto>
    suspend fun getFoodStatsForDate(date: String): Result<com.barath.common.dto.DailyMessStatsDto>
    suspend fun getWastage(date: String): Result<com.barath.common.dto.MessWastageDto>
    suspend fun saveWastage(request: com.barath.common.dto.MessWastageRequest): Result<com.barath.common.dto.MessWastageDto>
    suspend fun clearCache()
}
