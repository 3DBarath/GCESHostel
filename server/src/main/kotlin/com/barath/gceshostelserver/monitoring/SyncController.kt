package com.barath.gceshostelserver.monitoring

import com.barath.common.dto.ApiResponse
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.web.bind.annotation.*

// DEV_ADMIN-only sync dashboard - secured via SecurityConfig devAdminAuthManager for /api/admin/monitor/*
@RestController
@RequestMapping("/api/admin/monitor/sync")
class SyncController(
    private val syncDashboardService: SyncDashboardService,
    @Autowired(required = false) private val incrementalSyncService: com.barath.gceshostelserver.service.IncrementalSyncService?
) {
    // Lightweight status for dashboard polling (every 30s). No per-table scans.
    @GetMapping
    fun getStatus(): ApiResponse<SyncDashboardService.SyncDashboardResponse> {
        return ApiResponse(success = true, data = syncDashboardService.getStatus())
    }

    // Deep check - per-table pending deltas + drift sample. Expensive, call on demand.
    @GetMapping("/deep")
    fun getDeepStatus(): ApiResponse<Map<String, Any>> {
        return ApiResponse(success = true, data = syncDashboardService.getDeepStatus())
    }

    // Manual trigger - runs incremental push now. DEV_ADMIN only.
    @PostMapping("/trigger")
    fun triggerSync(): ApiResponse<Any> {
        val svc = incrementalSyncService
            ?: return ApiResponse(success = false, message = "Sync not enabled on this instance (SYNC_ENABLED=false)")
        return try {
            val result = svc.triggerManualSync()
            ApiResponse(success = true, message = "Sync triggered: pushed ${result.pushed} rows in ${result.durationMs}ms", data = result)
        } catch (e: IllegalStateException) {
            ApiResponse(success = false, message = e.message ?: "Sync not ready")
        } catch (e: Exception) {
            ApiResponse(success = false, message = "Sync failed: ${e.message}", data = mapOf("error" to (e.message ?: "unknown")))
        }
    }
}
