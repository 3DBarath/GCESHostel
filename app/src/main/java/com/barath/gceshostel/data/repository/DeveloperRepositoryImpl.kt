package com.barath.gceshostel.data.repository

import com.barath.common.dto.MonitorResponse
import com.barath.common.dto.SystemStatusResponse
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.data.cloud.safeApiCall
import com.barath.gceshostel.data.cloud.safeApiMessage
import com.barath.gceshostel.domain.repository.DeveloperRepository
import javax.inject.Inject

class DeveloperRepositoryImpl @Inject constructor(
    private val apiService: ApiService
) : DeveloperRepository {

    override suspend fun triggerSnapshot(): Result<String> {
        return safeApiMessage { apiService.triggerSnapshot() }
    }

    override suspend fun triggerReminder(index: Int): Result<String> {
        return safeApiMessage { apiService.triggerReminder(index) }
    }

    override suspend fun getMonitorMetrics(): Result<MonitorResponse> {
        return safeApiCall {
            val response = apiService.getMonitorMetrics()
            if (response.success && response.data != null) {
                response.data!!
            } else {
                throw Exception(response.message ?: "Failed to fetch monitor metrics")
            }
        }
    }

    override suspend fun resetMonitorMetrics(): Result<String> {
        return safeApiMessage { apiService.resetMonitorMetrics() }
    }

    override suspend fun getSlowestEndpoints(topN: Int): Result<MonitorResponse> {
        return safeApiCall {
            val response = apiService.getSlowestEndpoints(topN)
            if (response.success && response.data != null) {
                response.data!!
            } else {
                throw Exception(response.message ?: "Failed to fetch slowest endpoints")
            }
        }
    }

    override suspend fun getSystemStatus(): Result<SystemStatusResponse> {
        return safeApiCall {
            val response = apiService.getSystemStatus()
            if (response.isSuccessful && response.body() != null) {
                response.body()!!
            } else {
                throw Exception("Failed to fetch system status: ${response.code()}")
            }
        }
    }
}
