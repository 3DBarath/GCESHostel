package com.barath.gceshostelserver.service

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.event.EventListener
import org.springframework.dao.DataAccessException
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import java.time.Duration
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

@Service
@ConditionalOnProperty(name = ["app.sync.enabled"], havingValue = "true")
class IncrementalSyncService(
    private val localJdbc: JdbcTemplate,
    private val cloudJdbc: JdbcTemplate
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Value("\${app.sync.batch-size:500}")
    private var batchSize: Int = 500

    @Value("\${app.sync.repair-interval-ms:3600000}")
    private var repairIntervalMs: Long = 3600000

    private val startupDone = AtomicBoolean(false)
    private val startupFailed = AtomicBoolean(false)

    data class SyncRunResult(
        val startedAt: OffsetDateTime,
        val finishedAt: OffsetDateTime,
        val durationMs: Long,
        val pulled: Int = 0,
        val pushed: Int = 0,
        val error: String? = null
    )

    private val lastStartupResult = AtomicReference<SyncRunResult?>(null)
    private val lastPeriodicResult = AtomicReference<SyncRunResult?>(null)
    private val lastHardResult = AtomicReference<HardSyncResult?>(null)
    private val hardSyncRunning = AtomicBoolean(false)
    private val repairRunning = AtomicBoolean(false)

    private val tables = listOf(
        "departments", "system_settings", "inventory_categories", "inventory_items",
        "users", "students", "staffs", "staff_app_roles",
        "menu_tokens", "weekly_menus", "weekly_diet_plans", "student_daily_status",
        "complaints", "menu_reviews", "announcements",
        "inventory_stocks", "student_token_history", "daily_mess_stats", "daily_system_stats",
        "refresh_tokens", "user_sessions", "admin_audit_log", "notification_log",
        "student_active_tokens", "student_permanent_subscriptions"
    )

    @EventListener(ApplicationReadyEvent::class)
    @SchedulerLock(name = "gces-startup-recovery", lockAtMostFor = "5m", lockAtLeastFor = "10s")
    fun onStartup() {
        log.info("SYNC_ENABLED=true -> startup recovery (cloud<->local pull last-write-wins)")
        val started = OffsetDateTime.now(ZoneOffset.UTC)
        try {
            val lastSync = getLastSync()
            log.info("Last sync: {}", lastSync)
            val pullRes = syncDirection(cloudJdbc, localJdbc, lastSync, "pull")
            val pushRes = syncDirection(localJdbc, cloudJdbc, lastSync, "push")
            val totalFailed = pullRes.failedTables + pushRes.failedTables
            if (totalFailed == 0) {
                updateLastSync()
                startupDone.set(true)
            } else {
                startupFailed.set(true)
                log.warn("Startup sync partial failure: {} tables failed, NOT advancing sync_state watermark", totalFailed)
            }
            val finished = OffsetDateTime.now(ZoneOffset.UTC)
            val err = if (totalFailed > 0) "$totalFailed tables failed; watermark NOT advanced" else null
            val result = SyncRunResult(started, finished, Duration.between(started, finished).toMillis(), pullRes.rows, pushRes.rows, err)
            lastStartupResult.set(result)
            log.info("Startup sync done: pulled {} + pushed {} rows (failedTables={})", pullRes.rows, pushRes.rows, totalFailed)
        } catch (e: Exception) {
            startupFailed.set(true)
            val finished = OffsetDateTime.now(ZoneOffset.UTC)
            lastStartupResult.set(SyncRunResult(started, finished, Duration.between(started, finished).toMillis(), 0, 0, e.message))
            log.error("Startup sync failed (periodic push gated until next successful startup): {}", e.message, e)
        }
    }

    fun isStartupDone(): Boolean = startupDone.get()
    fun isStartupFailed(): Boolean = startupFailed.get()
    fun getLastStartupResult(): SyncRunResult? = lastStartupResult.get()
    fun getLastPeriodicResult(): SyncRunResult? = lastPeriodicResult.get()
    fun getLastHardResult(): HardSyncResult? = lastHardResult.get()
    fun isHardSyncRunning(): Boolean = hardSyncRunning.get()
    fun isRepairRunning(): Boolean = repairRunning.get()
    fun isSyncBusy(): Boolean = hardSyncRunning.get() || repairRunning.get()
    fun getSyncedTables(): List<String> = tables

    data class TableHardStats(
        val table: String,
        val srcCount: Long = 0,
        val deleted: Long = 0,
        val upserted: Long = 0,
        val error: String? = null
    )

    data class HardSyncResult(
        val direction: String,
        val startedAt: OffsetDateTime,
        val finishedAt: OffsetDateTime,
        val durationMs: Long,
        val tables: List<TableHardStats>,
        val totalDeleted: Long = 0,
        val totalUpserted: Long = 0,
        val error: String? = null
    )

    /**
     * Hard sync - one-direction full unconditional upsert of all src rows
     * (no updated_at filter). ADDITIVE ONLY: never deletes rows on either side.
     * direction=push: local -> cloud. direction=pull: cloud -> local.
     * Disables USER triggers on dest per table (keeps set_updated_at from rewriting timestamps),
     * re-enables afterwards, resets SERIAL sequences.
     * DEV_ADMIN only via SyncController confirm guard + ShedLock.
     */
    @SchedulerLock(name = "gces-hard-sync", lockAtMostFor = "30m", lockAtLeastFor = "1m")
    fun hardSync(direction: String): HardSyncResult {
        val dir = direction.lowercase()
        require(dir == "push" || dir == "pull") { "direction must be push or pull" }
        if (repairRunning.get()) {
            throw IllegalStateException("Repair check already running - retry later")
        }
        if (!hardSyncRunning.compareAndSet(false, true)) {
            throw IllegalStateException("Hard sync already running")
        }
        val src = if (dir == "push") localJdbc else cloudJdbc
        val dst = if (dir == "push") cloudJdbc else localJdbc
        val started = OffsetDateTime.now(ZoneOffset.UTC)
        log.warn("HARD SYNC started direction={} - full unconditional upsert (additive only, zero deletions)", dir)
        val stats = mutableListOf<TableHardStats>()
        try {
            // Unconditional upsert parent-first (NEVER delete any rows!)
            for (table in tables) {
                try {
                    if (!tableExists(src, table) || !tableExists(dst, table)) {
                        stats.add(TableHardStats(table, error = "missing on one side, skipped"))
                        continue
                    }
                    val srcCount = try {
                        src.queryForObject("SELECT count(*) FROM \"$table\"", Long::class.java) ?: 0
                    } catch (_: Exception) { 0 }
                    val upserted = hardUpsertAll(src, dst, table)
                    stats.add(TableHardStats(table, srcCount = srcCount, deleted = 0, upserted = upserted))
                } catch (e: Exception) {
                    log.warn("Hard sync upsert phase failed for {}: {}", table, e.message)
                    stats.add(TableHardStats(table, error = e.message))
                }
            }
            val failed = stats.count { it.error != null }
            if (failed == 0) {
                updateLastSyncHard(dir)
            } else {
                log.warn("HARD SYNC partial failure: {}/{} tables failed, NOT advancing sync_state watermark", failed, stats.size)
            }
            val finished = OffsetDateTime.now(ZoneOffset.UTC)
            val result = HardSyncResult(
                direction = dir, startedAt = started, finishedAt = finished,
                durationMs = Duration.between(started, finished).toMillis(),
                tables = stats,
                totalDeleted = 0,
                totalUpserted = stats.sumOf { it.upserted },
                error = if (failed > 0) "$failed/${stats.size} tables failed, watermark NOT advanced" else null
            )
            lastHardResult.set(result)
            log.warn("HARD SYNC done direction={} upserted={} in {}ms", dir, result.totalUpserted, result.durationMs)
            return result
        } catch (e: Exception) {
            val finished = OffsetDateTime.now(ZoneOffset.UTC)
            val result = HardSyncResult(dir, started, finished, Duration.between(started, finished).toMillis(), stats, error = e.message)
            lastHardResult.set(result)
            throw e
        } finally {
            hardSyncRunning.set(false)
        }
    }

    private fun hardUpsertAll(src: JdbcTemplate, dst: JdbcTemplate, table: String): Long {
        val (cols, pk, _) = meta(src, table)
        if (cols.isEmpty()) return 0
        // Keyset pagination on PK (stable under concurrent writes, unlike LIMIT/OFFSET).
        // No-PK tables fall back to OFFSET on first column (rare).
        val orderBy = if (pk.isNotEmpty()) pk.joinToString(",") { "\"$it\" ASC" } else "\"${cols.first()}\" ASC"
        val selectCols = cols.joinToString(",") { "\"$it\"" }
        disableUserTriggers(dst, table)
        try {
            var total = 0L
            if (pk.isEmpty()) {
                var offset = 0
                while (true) {
                    val rows = src.queryForList(
                        "SELECT $selectCols FROM \"$table\" ORDER BY $orderBy LIMIT ? OFFSET ?",
                        5000, offset
                    )
                    if (rows.isEmpty()) break
                    for (batch in rows.chunked(batchSize)) {
                        upsertBatchHard(dst, table, cols, pk, batch)
                    }
                    total += rows.size
                    log.info("  hard {}: {} rows (offset {})", table, rows.size, offset)
                    if (rows.size < 5000) break
                    offset += 5000
                }
            } else {
                var lastKeys: List<Any?>? = null
                while (true) {
                    val rows = if (lastKeys == null) {
                        src.queryForList("SELECT $selectCols FROM \"$table\" ORDER BY $orderBy LIMIT ?", 5000)
                    } else if (pk.size == 1) {
                        src.queryForList(
                            "SELECT $selectCols FROM \"$table\" WHERE \"${pk[0]}\" > ? ORDER BY $orderBy LIMIT ?",
                            lastKeys[0], 5000
                        )
                    } else {
                        val tuple = pk.joinToString(",") { "\"$it\"" }
                        val placeholders = pk.joinToString(",") { "?" }
                        src.queryForList(
                            "SELECT $selectCols FROM \"$table\" WHERE ($tuple) > ($placeholders) ORDER BY $orderBy LIMIT ?",
                            *(lastKeys.toTypedArray()), 5000
                        )
                    }
                    if (rows.isEmpty()) break
                    for (batch in rows.chunked(batchSize)) {
                        upsertBatchHard(dst, table, cols, pk, batch)
                    }
                    total += rows.size
                    val last = rows.last()
                    lastKeys = pk.map { last[it] }
                    log.info("  hard {}: {} rows", table, rows.size)
                    if (rows.size < 5000) break
                }
            }
            resetSequences(dst, table, pk)
            return total
        } finally { enableUserTriggers(dst, table) }
    }

    private fun upsertBatchHard(dst: JdbcTemplate, table: String, cols: List<String>, pk: List<String>, batch: List<Map<String, Any>>) {
        if (batch.isEmpty()) return
        val colsQ = cols.joinToString(",") { "\"$it\"" }
        val placeholders = cols.joinToString(",") { "?" }
        // unconditional overwrite - no updated_at WHERE clause
        val setClause = if (pk.isNotEmpty()) {
            cols.filter { it !in pk }.joinToString(",") { "\"$it\"=EXCLUDED.\"$it\"" }.ifEmpty { "\"${cols.first()}\"=EXCLUDED.\"${cols.first()}\"" }
        } else ""
        val sql = when {
            pk.isNotEmpty() -> "INSERT INTO \"$table\" ($colsQ) VALUES ($placeholders) ON CONFLICT (${pk.joinToString(",") { "\"$it\"" }}) DO UPDATE SET $setClause"
            else -> "INSERT INTO \"$table\" ($colsQ) VALUES ($placeholders) ON CONFLICT DO NOTHING"
        }
        val args = batch.map { row -> cols.map { row[it] }.toTypedArray() }
        dst.batchUpdate(sql, args)
    }

    private fun disableUserTriggers(jdbc: JdbcTemplate, table: String): Boolean {
        return try {
            jdbc.execute("ALTER TABLE \"$table\" DISABLE TRIGGER USER")
            true
        } catch (e: Exception) {
            // Loud: if the sync user is not table owner this silently no-ops and
            // set_updated_at rewrites updated_at=now() on dst -> perpetual drift.
            log.warn("DISABLE TRIGGER USER failed for {} (need table owner; timestamps may be rewritten): {}", table, e.message)
            false
        }
    }

    private fun enableUserTriggers(jdbc: JdbcTemplate, table: String) {
        try { jdbc.execute("ALTER TABLE \"$table\" ENABLE TRIGGER USER") }
        catch (e: Exception) { log.warn("ENABLE TRIGGER USER failed for {}: {}", table, e.message) }
    }

    private fun resetSequences(jdbc: JdbcTemplate, table: String, pk: List<String>) {
        for (col in pk) {
            try {
                val seq = jdbc.queryForObject("SELECT pg_get_serial_sequence(?, ?)", String::class.java, table, col)
                if (!seq.isNullOrBlank()) {
                    jdbc.execute("SELECT setval('$seq', COALESCE((SELECT max(\"$col\") FROM \"$table\"), 0) + 1, false)")
                }
            } catch (e: Exception) { log.debug("resetSequences failed {}.{}: {}", table, col, e.message) }
        }
    }

    private fun updateLastSyncHard(dir: String) {
        val now = OffsetDateTime.now(ZoneOffset.UTC)
        try { localJdbc.update("UPDATE sync_state SET last_sync_at = ?, last_sync_direction=? WHERE id=1", now, "hard-$dir") } catch (e: Exception) { log.warn("Failed to update local sync_state: {}", e.message) }
        try { cloudJdbc.update("UPDATE sync_state SET last_sync_at = ?, last_sync_direction=? WHERE id=1", now, "hard-$dir") } catch (e: Exception) { log.warn("Failed to update cloud sync_state: {}", e.message) }
        try { java.io.File(System.getProperty("user.home") + "/.cache/gces_last_sync").apply { parentFile.mkdirs(); writeText(now.toString()) } } catch (_: Exception) {}
    }

    @Scheduled(fixedDelayString = "\${app.sync.interval-ms:600000}")
    @SchedulerLock(name = "gces-periodic-push", lockAtMostFor = "5m", lockAtLeastFor = "30s")
    fun periodicPush() {
        if (!startupDone.get()) {
            if (startupFailed.get()) log.warn("Skipping periodic push: startup recovery not yet succeeded")
            else log.debug("Skipping periodic push: startup not yet completed")
            return
        }
        if (isSyncBusy()) {
            log.info("Skipping periodic push: hard sync or repair running")
            return
        }
        val started = OffsetDateTime.now(ZoneOffset.UTC)
        try {
            val lastSync = getLastSync()
            val res = syncDirection(localJdbc, cloudJdbc, lastSync, "push")
            if (res.failedTables > 0) {
                log.warn("Periodic push partial failure: {} tables failed, NOT advancing sync_state watermark", res.failedTables)
            } else if (res.rows > 0) {
                updateLastSync()
                log.info("Periodic push: {} rows since {}", res.rows, lastSync)
            } else {
                log.debug("Periodic push: 0 deltas since {}", lastSync)
            }
            val finished = OffsetDateTime.now(ZoneOffset.UTC)
            val err = if (res.failedTables > 0) "${res.failedTables} tables failed; watermark NOT advanced" else null
            lastPeriodicResult.set(SyncRunResult(started, finished, Duration.between(started, finished).toMillis(), 0, res.rows, err))
        } catch (e: Exception) {
            val finished = OffsetDateTime.now(ZoneOffset.UTC)
            lastPeriodicResult.set(SyncRunResult(started, finished, Duration.between(started, finished).toMillis(), 0, 0, e.message))
            log.error("Periodic push failed: {}", e.message, e)
        }
    }

    /**
     * Manual trigger for dashboard - runs same logic as periodicPush but returns result.
     * Caller should ensure DEV_ADMIN auth.
     */
    fun triggerManualSync(): SyncRunResult {
        if (!startupDone.get() && !startupFailed.get()) {
            throw IllegalStateException("Startup sync not yet completed - try again shortly")
        }
        if (isSyncBusy()) {
            throw IllegalStateException("Hard sync or repair already running - retry later")
        }
        val started = OffsetDateTime.now(ZoneOffset.UTC)
        return try {
            val lastSync = getLastSync()
            val res = syncDirection(localJdbc, cloudJdbc, lastSync, "push")
            if (res.failedTables == 0 && res.rows > 0) {
                updateLastSync()
            } else if (res.failedTables > 0) {
                log.warn("Manual sync partial failure: {} tables failed, NOT advancing sync_state watermark", res.failedTables)
            }
            val finished = OffsetDateTime.now(ZoneOffset.UTC)
            val err = if (res.failedTables > 0) "${res.failedTables} tables failed; watermark NOT advanced" else null
            val result = SyncRunResult(started, finished, Duration.between(started, finished).toMillis(), 0, res.rows, err)
            lastPeriodicResult.set(result)
            result
        } catch (e: Exception) {
            val finished = OffsetDateTime.now(ZoneOffset.UTC)
            val result = SyncRunResult(started, finished, Duration.between(started, finished).toMillis(), 0, 0, e.message)
            lastPeriodicResult.set(result)
            throw e
        }
    }

    fun getLastSyncForDashboard(): OffsetDateTime = getLastSync()

    @Scheduled(fixedDelayString = "\${app.sync.repair-interval-ms:3600000}")
    @SchedulerLock(name = "gces-repair-check", lockAtMostFor = "10m", lockAtLeastFor = "5m")
    fun repairCheck() {
        repairCheckInternal(manual = false)
    }

    fun repairCheckManual(): Int {
        return repairCheckInternal(manual = true)
    }

    private fun repairCheckInternal(manual: Boolean): Int {
        if (!startupDone.get()) {
            if (manual) throw IllegalStateException("Startup sync not yet completed - try again shortly")
            log.debug("Skipping repair check: startup not done")
            return 0
        }
        if (hardSyncRunning.get()) {
            if (manual) throw IllegalStateException("Hard sync already running - retry later")
            log.info("Skipping repair check: hard sync running")
            return 0
        }
        if (!repairRunning.compareAndSet(false, true)) {
            if (manual) throw IllegalStateException("Repair already running")
            log.info("Skipping repair check: repair already running")
            return 0
        }
        try {
            log.info("Running repair check (full drift detection)")
            var repaired = 0
            var failedTables = 0
            for (table in tables) {
                try {
                    if (!tableExists(localJdbc, table) || !tableExists(cloudJdbc, table)) continue
                    val hasUpdatedLocal = hasUpdatedColumn(localJdbc, table)
                    val hasUpdatedCloud = hasUpdatedColumn(cloudJdbc, table)
                    // cheap check: count + max(updated_at)
                    val localStats = getStats(localJdbc, table, hasUpdatedLocal)
                    val cloudStats = getStats(cloudJdbc, table, hasUpdatedCloud)
                    if (localStats == cloudStats) continue
                    log.warn("Drift detected in {}: local={} cloud={} -> repairing via full upsert", table, localStats, cloudStats)
                    // Local wins on equal timestamps (second pass reads back first pass).
                    // Last-write-wins only when updated_at differs.
                    val fixed = repairTable(table)
                    repaired += fixed
                    log.info("Repaired {}: {} rows", table, fixed)
                } catch (e: Exception) {
                    failedTables++
                    log.warn("Repair check failed for {}: {}", table, e.message)
                }
            }
            // Only advance watermark on clean run - else incremental would skip failed rows.
            if (repaired > 0 && failedTables == 0) {
                updateLastSync()
                log.info("Repair check completed: fixed {} rows across drifted tables", repaired)
            } else if (failedTables > 0) {
                log.warn("Repair check completed with {}/{} tables failed, NOT advancing watermark", failedTables, tables.size)
            } else {
                log.info("Repair check completed: no drift")
            }
            if (manual && failedTables > 0) throw IllegalStateException("$failedTables table(s) failed during repair - see logs, watermark NOT advanced")
            return repaired
        } finally {
            repairRunning.set(false)
        }
    }

    private fun hasUpdatedColumn(jdbc: JdbcTemplate, table: String): Boolean {
        return try {
            jdbc.queryForObject(
                "SELECT 1 FROM information_schema.columns WHERE table_schema='public' AND table_name=? AND column_name='updated_at' LIMIT 1",
                Int::class.java, table
            ) != null
        } catch (_: Exception) { false }
    }

    private fun normalizeSyncMax(v: Any?): String {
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

    private fun getStats(jdbc: JdbcTemplate, table: String, hasUpdated: Boolean): String {
        return try {
            if (hasUpdated) {
                val row = jdbc.queryForMap("SELECT count(*) as cnt, max(updated_at) as mx FROM \"$table\"")
                "${row["cnt"]}|${normalizeSyncMax(row["mx"])}"
            } else {
                val cnt = jdbc.queryForObject("SELECT count(*) FROM \"$table\"", Long::class.java) ?: 0
                "cnt=$cnt"
            }
        } catch (e: Exception) { "err:${e.message}" }
    }

    private fun repairTable(table: String): Int {
        // For drifted table, do full bidirectional sync ordered by updated_at if exists, else by PK.
        // Returns rows actually written (update counts), not rows scanned.
        var total = 0
        total += syncFullDirection(localJdbc, cloudJdbc, table)
        total += syncFullDirection(cloudJdbc, localJdbc, table)
        return total
    }

    private fun syncFullDirection(src: JdbcTemplate, dst: JdbcTemplate, table: String): Int {
        val (cols, pk, hasUpdated) = meta(src, table)
        if (cols.isEmpty()) return 0
        // Keyset pagination: (updated_at, pk...) when updated_at exists, else PK.
        // Stable under concurrent writes, unlike OFFSET.
        val tieBreaker = if (pk.isNotEmpty()) pk.joinToString(",") { "\"$it\" ASC" } else "\"${cols.first()}\" ASC"
        val orderBy = if (hasUpdated) "\"updated_at\" ASC, $tieBreaker" else tieBreaker
        val selectCols = cols.joinToString(",") { "\"$it\"" }
        // Preserve original updated_at - don't let set_updated_at bump repaired rows.
        disableUserTriggers(dst, table)
        try {
            var totalFixed = 0
            if (pk.isEmpty() && !hasUpdated) {
                var offset = 0
                while (true) {
                    val rows = src.queryForList(
                        "SELECT $selectCols FROM \"$table\" ORDER BY $orderBy LIMIT ? OFFSET ?",
                        5000, offset
                    )
                    if (rows.isEmpty()) break
                    for (batch in rows.chunked(batchSize)) {
                        totalFixed += upsertBatchRepair(dst, table, cols, pk, hasUpdated, batch)
                    }
                    if (rows.size < 5000) break
                    offset += 5000
                }
                return totalFixed
            }
            // Keyset must cover the full ORDER BY or same-timestamp rows are skipped.
            // No-PK + updated_at: fall back to first column as tiebreaker in the key.
            val keyCols = if (hasUpdated) listOf("updated_at") + (if (pk.isNotEmpty()) pk else listOf(cols.first())) else pk.toList()
            val keyTuple = keyCols.joinToString(",") { "\"$it\"" }
            val keyPlaceholders = keyCols.joinToString(",") { "?" }
            var lastKeys: List<Any?>? = null
            while (true) {
                val rows = if (lastKeys == null) {
                    src.queryForList("SELECT $selectCols FROM \"$table\" ORDER BY $orderBy LIMIT ?", 5000)
                } else if (keyCols.size == 1) {
                    src.queryForList(
                        "SELECT $selectCols FROM \"$table\" WHERE $keyTuple > ? ORDER BY $orderBy LIMIT ?",
                        lastKeys[0], 5000
                    )
                } else {
                    src.queryForList(
                        "SELECT $selectCols FROM \"$table\" WHERE ($keyTuple) > ($keyPlaceholders) ORDER BY $orderBy LIMIT ?",
                        *(lastKeys.toTypedArray()), 5000
                    )
                }
                if (rows.isEmpty()) break
                for (batch in rows.chunked(batchSize)) {
                    totalFixed += upsertBatchRepair(dst, table, cols, pk, hasUpdated, batch)
                }
                val last = rows.last()
                lastKeys = keyCols.map { last[it] }
                if (rows.size < 5000) break
            }
            return totalFixed
        } catch (e: Exception) {
            log.warn("syncFullDirection {} failed: {}", table, e.message)
            throw e
        } finally {
            enableUserTriggers(dst, table)
        }
    }

    private fun sumUpdateCounts(counts: IntArray, batchSize: Int): Int {
        var total = 0
        for (c in counts) {
            when {
                c >= 0 -> total += c
                c == java.sql.Statement.SUCCESS_NO_INFO -> total += 1
                // EXECUTE_FAILED (-3) contributes 0
            }
        }
        return total
    }

    private fun upsertBatchRepair(dst: JdbcTemplate, table: String, cols: List<String>, pk: List<String>, hasUpdated: Boolean, batch: List<Map<String, Any>>): Int {
        if (batch.isEmpty()) return 0
        val colsQ = cols.joinToString(",") { "\"$it\"" }
        val placeholders = cols.joinToString(",") { "?" }
        val setClause = if (pk.isNotEmpty()) {
            cols.filter { it !in pk }.joinToString(",") { "\"$it\"=EXCLUDED.\"$it\"" }.ifEmpty { "\"${cols.first()}\"=EXCLUDED.\"${cols.first()}\"" }
        } else ""
        // For repair, allow overwrite when timestamps equal but data differs: use >= and also check IS DISTINCT FROM
        val sql = when {
            pk.isNotEmpty() && hasUpdated -> "INSERT INTO \"$table\" ($colsQ) VALUES ($placeholders) ON CONFLICT (${pk.joinToString(",") { "\"$it\"" }}) DO UPDATE SET $setClause WHERE EXCLUDED.\"updated_at\" >= \"$table\".\"updated_at\" AND (EXCLUDED.* IS DISTINCT FROM \"$table\".*)"
            pk.isNotEmpty() -> "INSERT INTO \"$table\" ($colsQ) VALUES ($placeholders) ON CONFLICT (${pk.joinToString(",") { "\"$it\"" }}) DO UPDATE SET $setClause WHERE (EXCLUDED.* IS DISTINCT FROM \"$table\".*)"
            else -> "INSERT INTO \"$table\" ($colsQ) VALUES ($placeholders) ON CONFLICT DO NOTHING"
        }
        val args = batch.map { row -> cols.map { row[it] }.toTypedArray() }
        try {
            return sumUpdateCounts(dst.batchUpdate(sql, args), batch.size)
        } catch (e: Exception) {
            // fallback without IS DISTINCT FROM if postgres version doesn't support row IS DISTINCT FROM
            log.debug("Repair upsert with IS DISTINCT FROM failed for {} (fallback): {}", table, e.message)
            val fallbackSql = when {
                pk.isNotEmpty() && hasUpdated -> "INSERT INTO \"$table\" ($colsQ) VALUES ($placeholders) ON CONFLICT (${pk.joinToString(",") { "\"$it\"" }}) DO UPDATE SET $setClause WHERE EXCLUDED.\"updated_at\" >= \"$table\".\"updated_at\""
                pk.isNotEmpty() -> "INSERT INTO \"$table\" ($colsQ) VALUES ($placeholders) ON CONFLICT (${pk.joinToString(",") { "\"$it\"" }}) DO UPDATE SET $setClause"
                else -> "INSERT INTO \"$table\" ($colsQ) VALUES ($placeholders) ON CONFLICT DO NOTHING"
            }
            return sumUpdateCounts(dst.batchUpdate(fallbackSql, args), batch.size)
        }
    }

    private fun getLastSync(): OffsetDateTime {
        return try {
            val ts = localJdbc.queryForObject("SELECT last_sync_at FROM sync_state WHERE id=1", OffsetDateTime::class.java)
            ts ?: OffsetDateTime.of(1970, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC)
        } catch (e: DataAccessException) {
            // distinguish missing table vs connection failure by message
            val msg = e.message ?: ""
            if (msg.contains("sync_state") || msg.contains("does not exist")) {
                log.warn("sync_state not found (V48 not yet migrated), using epoch")
            } else {
                log.warn("Failed to read sync_state, using epoch: {}", e.message)
            }
            OffsetDateTime.of(1970, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC)
        }
    }

    private fun updateLastSync() {
        val now = OffsetDateTime.now(ZoneOffset.UTC)
        try { localJdbc.update("UPDATE sync_state SET last_sync_at = ?, last_sync_direction='push' WHERE id=1", now) } catch (e: Exception) { log.warn("Failed to update local sync_state: {}", e.message) }
        try { cloudJdbc.update("UPDATE sync_state SET last_sync_at = ?, last_sync_direction='push' WHERE id=1", now) } catch (e: Exception) { log.warn("Failed to update cloud sync_state: {}", e.message) }
        try { java.io.File(System.getProperty("user.home") + "/.cache/gces_last_sync").apply { parentFile.mkdirs(); writeText(now.toString()) } } catch (_: Exception) {}
    }

    private data class DirectionResult(val rows: Int, val failedTables: Int)

    private fun syncDirection(src: JdbcTemplate, dst: JdbcTemplate, lastSync: OffsetDateTime, dir: String): DirectionResult {
        var total = 0
        var failed = 0
        for (table in tables) {
            try {
                if (!tableExists(src, table) || !tableExists(dst, table)) continue
                val (cols, pk, hasUpdated) = meta(src, table)
                if (cols.isEmpty()) continue
                if (!hasUpdated) {
                    log.debug("Skipping {} {}: no updated_at (V48 not yet applied)", dir, table)
                    continue
                }
                var offset = 0
                while (true) {
                    val rows = src.queryForList(
                        "SELECT ${cols.joinToString(",") { "\"$it\"" }} FROM \"$table\" WHERE \"updated_at\" > ? ORDER BY \"updated_at\" ASC LIMIT ? OFFSET ?",
                        lastSync, 5000, offset
                    )
                    if (rows.isEmpty()) break
                    for (batch in rows.chunked(batchSize)) {
                        upsertBatch(dst, table, cols, pk, true, batch)
                    }
                    total += rows.size
                    log.info("  {} {}: {} rows (offset {})", dir, table, rows.size, offset)
                    if (rows.size < 5000) break
                    offset += 5000
                }
            } catch (e: Exception) {
                failed++
                log.warn("  {} {} failed: {}", dir, table, e.message)
            }
        }
        return DirectionResult(total, failed)
    }

    private fun tableExists(jdbc: JdbcTemplate, table: String): Boolean {
        return try {
            jdbc.queryForObject("SELECT 1 FROM pg_tables WHERE schemaname='public' AND tablename=? LIMIT 1", Int::class.java, table) != null
        } catch (_: Exception) { false }
    }

    private data class Meta(val cols: List<String>, val pk: List<String>, val hasUpdated: Boolean)

    private fun meta(jdbc: JdbcTemplate, table: String): Meta {
        val cols = jdbc.queryForList("SELECT column_name FROM information_schema.columns WHERE table_schema='public' AND table_name=? ORDER BY ordinal_position", String::class.java, table)
        val pk = jdbc.queryForList(
            "SELECT kcu.column_name FROM information_schema.table_constraints tc JOIN information_schema.key_column_usage kcu ON tc.constraint_name=kcu.constraint_name AND tc.table_name=kcu.table_name WHERE tc.table_name=? AND tc.constraint_type='PRIMARY KEY' ORDER BY kcu.ordinal_position",
            String::class.java, table
        )
        val hasUpdated = jdbc.queryForObject("SELECT 1 FROM information_schema.columns WHERE table_schema='public' AND table_name=? AND column_name='updated_at' LIMIT 1", Int::class.java, table) != null
        return Meta(cols, pk, hasUpdated)
    }

    private fun upsertBatch(dst: JdbcTemplate, table: String, cols: List<String>, pk: List<String>, hasUpdated: Boolean, batch: List<Map<String, Any>>) {
        if (batch.isEmpty()) return
        val colsQ = cols.joinToString(",") { "\"$it\"" }
        val placeholders = cols.joinToString(",") { "?" }
        val setClause = if (pk.isNotEmpty()) {
            cols.filter { it !in pk }.joinToString(",") { "\"$it\"=EXCLUDED.\"$it\"" }.ifEmpty { "\"${cols.first()}\"=EXCLUDED.\"${cols.first()}\"" }
        } else ""
        val sql = when {
            pk.isNotEmpty() && hasUpdated -> "INSERT INTO \"$table\" ($colsQ) VALUES ($placeholders) ON CONFLICT (${pk.joinToString(",") { "\"$it\"" }}) DO UPDATE SET $setClause WHERE EXCLUDED.\"updated_at\" > \"$table\".\"updated_at\""
            pk.isNotEmpty() -> "INSERT INTO \"$table\" ($colsQ) VALUES ($placeholders) ON CONFLICT (${pk.joinToString(",") { "\"$it\"" }}) DO UPDATE SET $setClause"
            else -> "INSERT INTO \"$table\" ($colsQ) VALUES ($placeholders) ON CONFLICT DO NOTHING"
        }
        val args = batch.map { row -> cols.map { row[it] }.toTypedArray() }
        dst.batchUpdate(sql, args)
    }
}
