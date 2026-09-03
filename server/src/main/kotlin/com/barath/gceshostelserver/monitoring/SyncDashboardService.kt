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

    // information_schema lookups never change at runtime - cache per table to halve
    // per-poll queries (was ~2 extra queries per table per DB on every 30s poll).
    private val updatedColCache = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

    // Full content hash is O(n log n) - skip for large tables, counts suffice there.
    private val hashRowThreshold: Long = 10000L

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

    fun getStatus(full: Boolean = false): SyncDashboardResponse {
        val localState = readSyncState(localJdbc, "local")
        val cloudState = if (cloudJdbc != null) readSyncState(cloudJdbc, "cloud") else null
        val cloudReachable = cloudState != null
        val lag = localState?.lastSyncAt?.let { Duration.between(it, OffsetDateTime.now(ZoneOffset.UTC)).seconds }

        // Light poll (default): timestamp comparison only - cheap.
        // full=true: real data check count + max(updated_at) per table.
        val cloud = cloudJdbc
        val contentCheck = if (full && cloud != null && localState != null && cloudState != null) {
            checkDataInSyncLight(cloud)
        } else null
        val inSync = when {
            contentCheck == null -> if (localState?.lastSyncAt != null && cloudState?.lastSyncAt != null) {
                Duration.between(localState.lastSyncAt, cloudState.lastSyncAt).abs().seconds < 5
            } else null
            contentCheck.isInSync -> true
            else -> false
        }
        // attach drift hint to response via lastPeriodicResult error if needed, but keep inSync accurate
        if (contentCheck != null && !contentCheck.isInSync) {
            log.warn("Data drift detected: {}", contentCheck.mismatchedTables.take(5))
        }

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

    private data class LightCheck(val isInSync: Boolean, val mismatchedTables: List<String>)

    private fun checkDataInSyncLight(cloud: JdbcTemplate): LightCheck {
        val tables = incrementalSyncService?.getSyncedTables() ?: listOf(
            "departments", "system_settings", "inventory_categories", "inventory_items",
            "users", "students", "staffs", "menu_tokens", "weekly_menus", "weekly_diet_plans",
            "student_daily_status", "complaints", "menu_reviews", "announcements",
            "inventory_stocks", "student_token_history", "daily_mess_stats", "daily_system_stats",
            "refresh_tokens", "user_sessions", "admin_audit_log", "notification_log",
            "student_active_tokens", "student_permanent_subscriptions"
        )
        val mismatched = mutableListOf<String>()
        for (table in tables) {
            try {
                // use count + max(updated_at) as cheap proxy for content hash
                val hasUpdatedLocal = hasUpdatedAtColumn(localJdbc, table)
                val hasUpdatedCloud = hasUpdatedAtColumn(cloud, table)
                val localStats = getTableStats(localJdbc, table, hasUpdatedLocal)
                val cloudStats = getTableStats(cloud, table, hasUpdatedCloud)
                if (localStats != cloudStats) {
                    mismatched.add("$table(local=$localStats, cloud=$cloudStats)")
                    if (mismatched.size >= 10) break
                }
            } catch (e: Exception) {
                log.debug("checkDataInSync failed for {}: {}", table, e.message)
                mismatched.add("$table(error)")
            }
        }
        return LightCheck(mismatched.isEmpty(), mismatched)
    }

    private fun hasUpdatedAtColumn(jdbc: JdbcTemplate, table: String): Boolean {
        // Keyed per data source: local and cloud schemas can diverge during migrations.
        val key = "${System.identityHashCode(jdbc)}:$table"
        updatedColCache[key]?.let { return it }
        return try {
            val present = jdbc.queryForObject(
                "SELECT 1 FROM information_schema.columns WHERE table_schema='public' AND table_name=? AND column_name='updated_at' LIMIT 1",
                Int::class.java, table
            ) != null
            updatedColCache[key] = present
            present
        } catch (_: Exception) { false }
    }

    // Normalize max(updated_at) to epoch-millis: raw toString() differs by driver mapping
    // (OffsetDateTime vs Timestamp vs String) and would report phantom drift every poll.
    private fun normalizeMx(v: Any?): String {
        if (v == null) return "null"
        return try {
            when (v) {
                is OffsetDateTime -> v.toInstant().toEpochMilli().toString()
                is java.sql.Timestamp -> v.time.toString()
                is java.util.Date -> v.time.toString()
                is java.time.LocalDateTime -> v.atOffset(ZoneOffset.UTC).toInstant().toEpochMilli().toString()
                is Number -> v.toLong().toString()
                is String -> try {
                    OffsetDateTime.parse(v).toInstant().toEpochMilli().toString()
                } catch (_: Exception) {
                    try {
                        java.time.Instant.parse(v).toEpochMilli().toString()
                    } catch (_: Exception) { v }
                }
                else -> v.toString()
            }
        } catch (_: Exception) { v.toString() }
    }

    private fun getTableStats(jdbc: JdbcTemplate, table: String, hasUpdated: Boolean): String {
        return try {
            if (hasUpdated) {
                val row = jdbc.queryForMap("SELECT count(*) as cnt, max(updated_at) as mx FROM \"$table\"")
                val cnt = row["cnt"]?.toString() ?: "0"
                val mx = normalizeMx(row["mx"])
                "cnt=$cnt|mx=$mx"
            } else {
                val cnt = jdbc.queryForObject("SELECT count(*) FROM \"$table\"", Long::class.java) ?: 0
                "cnt=$cnt|no_updated_at"
            }
        } catch (e: Exception) {
            "error:${e.message}"
        }
    }

    private fun computeContentHash(jdbc: JdbcTemplate, table: String): String? {
        return try {
            // deterministic hash of whole table content - ordered by row hash to avoid PK lookup
            // md5((t.*)::text) hashes each row's text representation, then string_agg sorted, then md5
            val sql = "SELECT COALESCE(md5(string_agg(md5((t.*)::text), '' ORDER BY md5((t.*)::text))), 'empty') FROM \"$table\" t"
            jdbc.queryForObject(sql, String::class.java)
        } catch (e: Exception) {
            log.debug("computeContentHash failed for {}: {}", table, e.message)
            null
        }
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

        // row counts + max(updated_at) + content hash for drift detection - all tables, not just 10.
        // Content hash is skipped for large tables (>10k rows): full scan + sort is too
        // expensive there; count+max(updated_at) is the signal and repair re-checks anyway.
        val drift = mutableMapOf<String, Map<String, Any?>>()
        if (cloudJdbc != null && base.cloudReachable) {
            for (table in base.syncedTables) {
                try {
                    val hasUpdatedLocal = hasUpdatedAtColumn(localJdbc, table)
                    val hasUpdatedCloud = hasUpdatedAtColumn(cloudJdbc, table)
                    val localStats = getTableStats(localJdbc, table, hasUpdatedLocal)
                    val cloudStats = getTableStats(cloudJdbc, table, hasUpdatedCloud)
                    val localCount = localJdbc.queryForObject("SELECT count(*) FROM \"$table\"", Long::class.java)
                    val cloudCount = cloudJdbc.queryForObject("SELECT count(*) FROM \"$table\"", Long::class.java)
                    val maxCount = maxOf(localCount ?: 0, cloudCount ?: 0)
                    // also compute full content hash for small drifted tables when counts match but data may differ
                    val localHash = if (localStats == cloudStats || maxCount > hashRowThreshold) null else computeContentHash(localJdbc, table)
                    val cloudHash = if (localStats == cloudStats || maxCount > hashRowThreshold) null else computeContentHash(cloudJdbc, table)
                    drift[table] = mapOf(
                        "local" to localCount, "cloud" to cloudCount,
                        "diff" to if (localCount != null && cloudCount != null) localCount - cloudCount else null,
                        "localStats" to localStats, "cloudStats" to cloudStats,
                        "hashMatch" to if (localHash != null && cloudHash != null) localHash == cloudHash else null,
                        "localHash" to localHash, "cloudHash" to cloudHash
                    )
                } catch (e: Exception) { drift[table] = mapOf("error" to e.message) }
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
