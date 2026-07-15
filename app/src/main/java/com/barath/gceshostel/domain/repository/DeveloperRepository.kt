package com.barath.gceshostel.domain.repository

import com.barath.common.dto.MonitorResponse
import com.barath.common.dto.SystemStatusResponse

interface DeveloperRepository {
    suspend fun triggerSnapshot(): Result<String>
    suspend fun triggerReminder(index: Int): Result<String>
    
    // Monitoring
    suspend fun getMonitorMetrics(): Result<MonitorResponse>
    suspend fun resetMonitorMetrics(): Result<String>
    suspend fun getSlowestEndpoints(topN: Int = 10): Result<MonitorResponse>
    suspend fun getSystemStatus(): Result<SystemStatusResponse>
}
