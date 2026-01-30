package com.barath.gceshostel.data.repository

import com.barath.common.dto.DailyStatusRequest
import com.barath.common.dto.DailyStatusResponse
import com.barath.common.dto.WeeklyDietPlanRequest
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.domain.repository.SmartFoodRepository
import javax.inject.Inject

class SmartFoodRepositoryImpl @Inject constructor(
    private val apiService: ApiService
) : SmartFoodRepository {

    override suspend fun updateWeeklyPlan(request: WeeklyDietPlanRequest): Result<String> {
        return try {
            val response = apiService.updateWeeklyPlan(request)
            Result.success(response)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getWeeklyPlan(userId: String): Result<WeeklyDietPlanRequest> {
        return try {
            val response = apiService.getWeeklyPlan(userId)
            Result.success(response)
        } catch (e: Exception) {
            Result.failure(e)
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
}
