package com.barath.gceshostel.data.repository

import com.barath.common.dto.EndpointMetricSummary
import com.barath.common.dto.MonitorResponse
import com.barath.common.dto.SyncDashboardResponse
import com.barath.common.dto.SyncRunResultDto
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

    override suspend fun getSlowestEndpoints(topN: Int): Result<List<EndpointMetricSummary>> {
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

    override suspend fun getSyncStatus(full: Boolean): Result<SyncDashboardResponse> {
        return safeApiCall {
            val response = apiService.getSyncStatus(full)
            if (response.success && response.data != null) response.data!!
            else throw Exception(response.message ?: "Failed to fetch sync status")
        }
    }

    override suspend fun getSyncDeepStatus(): Result<kotlinx.serialization.json.JsonObject> {
        return safeApiCall {
            val response = apiService.getSyncDeepStatus()
            if (response.success && response.data != null) response.data!!
            else throw Exception(response.message ?: "Failed to fetch sync deep status")
        }
    }

    override suspend fun triggerSync(): Result<SyncRunResultDto> {
        return safeApiCall {
            val response = apiService.triggerSync()
            if (response.success && response.data != null) response.data!!
            else throw Exception(response.message ?: "Sync trigger failed: ${response.message}")
        }
    }

    override suspend fun repairSync(): Result<kotlinx.serialization.json.JsonObject> {
        return safeApiCall {
            val response = apiService.repairSync()
            if (response.success && response.data != null) response.data!!
            else throw Exception(response.message ?: "Repair failed: ${response.message}")
        }
    }

    override suspend fun hardSync(direction: String): Result<kotlinx.serialization.json.JsonObject> {
        return safeApiCall {
            val response = apiService.hardSync(direction, "YES")
            if (response.success && response.data != null) response.data!!
            else throw Exception(response.message ?: "Hard sync failed: ${response.message}")
        }
    }

    override suspend fun hardStatus(): Result<kotlinx.serialization.json.JsonObject> {
        return safeApiCall {
            val response = apiService.hardStatus()
            if (response.success && response.data != null) response.data!!
            else throw Exception(response.message ?: "Hard status failed: ${response.message}")
        }
    }
}
