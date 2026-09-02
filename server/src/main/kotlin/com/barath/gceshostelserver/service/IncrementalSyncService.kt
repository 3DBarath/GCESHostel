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

    private val tables = listOf(
        "departments", "system_settings", "inventory_categories", "inventory_items",
        "users", "students", "staffs",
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
            val pulled = syncDirection(cloudJdbc, localJdbc, lastSync, "pull")
            val pushed = syncDirection(localJdbc, cloudJdbc, lastSync, "push")
            updateLastSync()
            startupDone.set(true)
            val finished = OffsetDateTime.now(ZoneOffset.UTC)
            val result = SyncRunResult(started, finished, Duration.between(started, finished).toMillis(), pulled, pushed, null)
            lastStartupResult.set(result)
            log.info("Startup sync done: pulled {} + pushed {} rows", pulled, pushed)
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
    fun getSyncedTables(): List<String> = tables

    @Scheduled(fixedDelayString = "\${app.sync.interval-ms:600000}")
    @SchedulerLock(name = "gces-periodic-push", lockAtMostFor = "5m", lockAtLeastFor = "30s")
    fun periodicPush() {
        if (!startupDone.get()) {
            if (startupFailed.get()) log.warn("Skipping periodic push: startup recovery not yet succeeded")
            else log.debug("Skipping periodic push: startup not yet completed")
            return
        }
        val started = OffsetDateTime.now(ZoneOffset.UTC)
        try {
            val lastSync = getLastSync()
            val count = syncDirection(localJdbc, cloudJdbc, lastSync, "push")
            if (count > 0) {
                updateLastSync()
                log.info("Periodic push: {} rows since {}", count, lastSync)
            } else {
                log.debug("Periodic push: 0 deltas since {}", lastSync)
            }
            val finished = OffsetDateTime.now(ZoneOffset.UTC)
            lastPeriodicResult.set(SyncRunResult(started, finished, Duration.between(started, finished).toMillis(), 0, count, null))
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
        val started = OffsetDateTime.now(ZoneOffset.UTC)
        return try {
            val lastSync = getLastSync()
            val count = syncDirection(localJdbc, cloudJdbc, lastSync, "push")
            if (count > 0) updateLastSync()
            val finished = OffsetDateTime.now(ZoneOffset.UTC)
            val result = SyncRunResult(started, finished, Duration.between(started, finished).toMillis(), 0, count, null)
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

    private fun syncDirection(src: JdbcTemplate, dst: JdbcTemplate, lastSync: OffsetDateTime, dir: String): Int {
        var total = 0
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
                log.warn("  {} {} failed: {}", dir, table, e.message)
            }
        }
        return total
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
