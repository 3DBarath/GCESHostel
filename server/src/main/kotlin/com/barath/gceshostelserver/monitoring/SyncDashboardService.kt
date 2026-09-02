package com.barath.gceshostelserver.monitoring

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Service
import java.time.Duration
import java.time.OffsetDateTime
import java.time.ZoneOffset

@Service
class SyncDashboardService(
    private val localJdbc: JdbcTemplate,
    @Autowired(required = false) private val cloudJdbc: JdbcTemplate?,
    @Autowired(required = false) private val incrementalSyncService: com.barath.gceshostelserver.service.IncrementalSyncService?
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Value("\${app.sync.enabled:false}")
    private var syncEnabled: Boolean = false

    @Value("\${app.sync.interval-ms:600000}")
    private var intervalMs: Long = 600000

    data class SyncDashboardResponse(
        val enabled: Boolean,
        val syncEnabledFlag: Boolean,
        val localSyncState: SyncState?,
        val cloudSyncState: SyncState?,
        val inSync: Boolean?,
        val lagSeconds: Long?,
        val cloudReachable: Boolean,
        val startupDone: Boolean?,
        val startupFailed: Boolean?,
        val lastStartupResult: Any?,
        val lastPeriodicResult: Any?,
        val syncedTables: List<String>,
        val intervalMs: Long,
        val serverTime: String
    )

    data class SyncState(
        val lastSyncAt: OffsetDateTime?,
        val lastSyncDirection: String?,
        val raw: Map<String, Any>?
    )

    fun getStatus(): SyncDashboardResponse {
        val localState = readSyncState(localJdbc, "local")
        val cloudState = if (cloudJdbc != null) readSyncState(cloudJdbc, "cloud") else null
        val cloudReachable = cloudState != null
        val inSync = if (localState?.lastSyncAt != null && cloudState?.lastSyncAt != null) {
            // consider in-sync if timestamps within 5 seconds
            Duration.between(localState.lastSyncAt, cloudState.lastSyncAt).abs().seconds < 5
        } else null
        val lag = localState?.lastSyncAt?.let { Duration.between(it, OffsetDateTime.now(ZoneOffset.UTC)).seconds }

        return SyncDashboardResponse(
            enabled = syncEnabled && cloudJdbc != null,
            syncEnabledFlag = syncEnabled,
            localSyncState = localState,
            cloudSyncState = cloudState,
            inSync = inSync,
            lagSeconds = lag,
            cloudReachable = cloudReachable,
            startupDone = incrementalSyncService?.isStartupDone(),
            startupFailed = incrementalSyncService?.isStartupFailed(),
            lastStartupResult = incrementalSyncService?.getLastStartupResult(),
            lastPeriodicResult = incrementalSyncService?.getLastPeriodicResult(),
            syncedTables = incrementalSyncService?.getSyncedTables() ?: listOf(
                "departments", "system_settings", "inventory_categories", "inventory_items",
                "users", "students", "staffs", "menu_tokens", "weekly_menus", "weekly_diet_plans",
                "student_daily_status", "complaints", "menu_reviews", "announcements",
                "inventory_stocks", "student_token_history", "daily_mess_stats", "daily_system_stats",
                "refresh_tokens", "user_sessions", "admin_audit_log", "notification_log",
                "student_active_tokens", "student_permanent_subscriptions"
            ),
            intervalMs = intervalMs,
            serverTime = OffsetDateTime.now(ZoneOffset.UTC).toString()
        )
    }

    fun getDeepStatus(): Map<String, Any> {
        val base = getStatus()
        val lastSync = try {
            localJdbc.queryForObject("SELECT last_sync_at FROM sync_state WHERE id=1", OffsetDateTime::class.java)
        } catch (_: Exception) { null }

        val pendingByTable = mutableMapOf<String, Long>()
        var totalPending = 0L
        if (lastSync != null) {
            for (table in base.syncedTables) {
                try {
                    val hasUpdated = localJdbc.queryForObject(
                        "SELECT 1 FROM information_schema.columns WHERE table_schema='public' AND table_name=? AND column_name='updated_at' LIMIT 1",
                        Int::class.java, table
                    ) != null
                    if (!hasUpdated) {
                        pendingByTable[table] = -1 // no updated_at
                        continue
                    }
                    val count = localJdbc.queryForObject(
                        "SELECT count(*) FROM \"$table\" WHERE \"updated_at\" > ?",
                        Long::class.java, lastSync
                    ) ?: 0
                    pendingByTable[table] = count
                    totalPending += count
                } catch (e: Exception) {
                    log.debug("Deep status failed for {}: {}", table, e.message)
                    pendingByTable[table] = -1
                }
            }
        }

        // row counts per table (local vs cloud) for drift detection - only if cloud reachable
        val drift = mutableMapOf<String, Map<String, Long?>>()
        if (cloudJdbc != null && base.cloudReachable) {
            for (table in base.syncedTables.take(10)) { // limit to first 10 to avoid overload, expand if needed
                try {
                    val localCount = localJdbc.queryForObject("SELECT count(*) FROM \"$table\"", Long::class.java)
                    val cloudCount = cloudJdbc.queryForObject("SELECT count(*) FROM \"$table\"", Long::class.java)
                    drift[table] = mapOf("local" to localCount, "cloud" to cloudCount, "diff" to if (localCount != null && cloudCount != null) localCount - cloudCount else null)
                } catch (_: Exception) { }
            }
        }

        return mapOf(
            "status" to base,
            "lastSyncAt" to (lastSync?.toString() ?: "unknown"),
            "totalPendingDeltas" to totalPending,
            "pendingByTable" to pendingByTable,
            "driftSample" to drift
        )
    }

    private fun readSyncState(jdbc: JdbcTemplate, label: String): SyncState? {
        return try {
            val row = jdbc.queryForMap("SELECT last_sync_at, last_sync_direction FROM sync_state WHERE id=1")
            val ts = row["last_sync_at"] as? OffsetDateTime
                ?: (row["last_sync_at"] as? java.sql.Timestamp)?.toInstant()?.atOffset(ZoneOffset.UTC)
                ?: (row["last_sync_at"] as? java.time.LocalDateTime)?.atOffset(ZoneOffset.UTC)
            SyncState(ts, row["last_sync_direction"] as? String, row)
        } catch (e: Exception) {
            log.debug("readSyncState {} failed: {}", label, e.message)
            null
        }
    }
}
