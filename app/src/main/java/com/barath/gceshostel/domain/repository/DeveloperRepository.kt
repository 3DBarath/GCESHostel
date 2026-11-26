package com.barath.gceshostel.domain.repository

import com.barath.common.dto.EndpointMetricSummary
import com.barath.common.dto.MonitorResponse
import com.barath.common.dto.SyncDashboardResponse
import com.barath.common.dto.SyncRunResultDto
import com.barath.common.dto.SystemStatusResponse

interface DeveloperRepository {
    suspend fun triggerSnapshot(): Result<String>
    suspend fun triggerReminder(index: Int): Result<String>
    
    // Monitoring
    suspend fun getMonitorMetrics(): Result<MonitorResponse>
    suspend fun resetMonitorMetrics(): Result<String>
    suspend fun getSlowestEndpoints(topN: Int = 10): Result<List<EndpointMetricSummary>>
    suspend fun getSystemStatus(): Result<SystemStatusResponse>

    // Sync Dashboard
    suspend fun getSyncStatus(full: Boolean = false): Result<SyncDashboardResponse>
    suspend fun getSyncDeepStatus(): Result<kotlinx.serialization.json.JsonObject>
    suspend fun triggerSync(): Result<SyncRunResultDto>
    suspend fun repairSync(): Result<kotlinx.serialization.json.JsonObject>
    suspend fun hardSync(direction: String): Result<kotlinx.serialization.json.JsonObject>
    suspend fun hardStatus(): Result<kotlinx.serialization.json.JsonObject>
}
