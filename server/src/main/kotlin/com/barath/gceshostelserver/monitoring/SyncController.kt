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
    // Lightweight status for dashboard polling (every 30s). Defaults to timestamp
    // comparison only; pass ?full=true for per-table count+max(updated_at) check.
    @GetMapping
    fun getStatus(@RequestParam(defaultValue = "false") full: Boolean): ApiResponse<SyncDashboardService.SyncDashboardResponse> {
        return ApiResponse(success = true, data = syncDashboardService.getStatus(full))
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

    // Force repair - full content comparison and bidirectional fix for drifted tables
    @PostMapping("/repair")
    fun repairSync(): ApiResponse<Any> {
        val svc = incrementalSyncService
            ?: return ApiResponse(success = false, message = "Sync not enabled on this instance (SYNC_ENABLED=false)")
        return try {
            val fixed = svc.repairCheckManual()
            ApiResponse(success = true, message = "Repair completed: $fixed rows fixed", data = syncDashboardService.getDeepStatus())
        } catch (e: IllegalStateException) {
            ApiResponse(success = false, message = e.message ?: "Repair not ready")
        } catch (e: Exception) {
            ApiResponse(success = false, message = "Repair failed: ${e.message}")
        }
    }

    // Hard sync - dest becomes exact mirror of src (overwrite + deletes propagate).
    // direction=push: local -> cloud (cloud overwritten). direction=pull: cloud -> local.
    // Requires confirm=YES. DEV_ADMIN only via /api/admin/monitor/** guard.
    @PostMapping("/hard")
    fun hardSync(
        @RequestParam(defaultValue = "push") direction: String,
        @RequestParam(defaultValue = "") confirm: String
    ): ApiResponse<Any> {
        val svc = incrementalSyncService
            ?: return ApiResponse(success = false, message = "Sync not enabled on this instance (SYNC_ENABLED=false)")
        val dir = direction.lowercase()
        if (dir != "push" && dir != "pull") {
            return ApiResponse(success = false, message = "direction must be push or pull")
        }
        if (confirm != "YES") {
            return ApiResponse(success = false, message = "Hard sync is destructive - retry with confirm=YES. direction=$dir will overwrite ${if (dir == "push") "cloud" else "local"}.")
        }
        if (svc.isHardSyncRunning() || svc.isRepairRunning()) {
            return ApiResponse(success = false, message = "Hard sync or repair already running")
        }
        return try {
            val result = svc.hardSync(dir)
            if (result.error != null) {
                ApiResponse(success = false, message = "Hard $dir partial failure: ${result.error}", data = result)
            } else {
                ApiResponse(success = true, message = "Hard $dir done: deleted ${result.totalDeleted} + upserted ${result.totalUpserted} rows in ${result.durationMs}ms", data = result)
            }
        } catch (e: IllegalArgumentException) {
            ApiResponse(success = false, message = e.message ?: "Invalid request")
        } catch (e: IllegalStateException) {
            ApiResponse(success = false, message = e.message ?: "Hard sync not ready")
        } catch (e: Exception) {
            ApiResponse(success = false, message = "Hard sync failed: ${e.message}")
        }
    }

    @GetMapping("/hard/status")
    fun hardStatus(): ApiResponse<Any> {
        val svc = incrementalSyncService
            ?: return ApiResponse(success = false, message = "Sync not enabled on this instance (SYNC_ENABLED=false)")
        return ApiResponse(success = true, data = mapOf("running" to svc.isHardSyncRunning(), "repairRunning" to svc.isRepairRunning(), "last" to svc.getLastHardResult()))
    }
}
