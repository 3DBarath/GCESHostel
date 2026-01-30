package com.barath.gceshostel.data.repository

import com.barath.common.dto.MenuRequest
import com.barath.common.dto.MenuResponse
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.domain.repository.MenuRepository
import javax.inject.Inject

class MenuRepositoryImpl @Inject constructor(
    private val apiService: ApiService
) : MenuRepository {

    override suspend fun createMenu(request: MenuRequest): Result<MenuResponse> {
        return try {
            val response = apiService.createMenu(request)
            Result.success(response)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getTodayMenu(): Result<List<MenuResponse>> {
        return try {
            val response = apiService.getTodayMenu()
            Result.success(response)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getTomorrowMenu(): Result<List<MenuResponse>> {
        return try {
            val response = apiService.getTomorrowMenu()
            Result.success(response)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getMenuForDate(date: String): Result<List<MenuResponse>> {
        return try {
            val response = apiService.getMenuForDate(date)
            Result.success(response)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
