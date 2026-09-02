package com.barath.gceshostelserver.monitoring

import org.slf4j.LoggerFactory
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service

/**
 * Periodically checks for orphaned rows that violate foreign-key constraints.
 *
 * FK constraints prevent NEW orphans from being created, but this check catches
 * code-level bugs (like empty-string IDs) or edge cases before they cause
 * visible user-facing issues.
 *
 * Runs daily and only notifies Telegram if violations exist, so it stays silent
 * on a healthy system.
 */
@Service
class FkIntegrityCheck(
    private val jdbc: JdbcTemplate
) {

    private val log = LoggerFactory.getLogger(javaClass)

    // Queries for each FK — one row per constraint, returns (table_name, count)
    private val QUERIES = listOf(
        "user_sessions.user_id" to """
            SELECT 'user_sessions' AS tbl, COUNT(*)::int AS cnt
            FROM user_sessions s
            WHERE NOT EXISTS (SELECT 1 FROM users u WHERE u.id = s.user_id)
        """,
        "refresh_tokens.user_id" to """
            SELECT 'refresh_tokens' AS tbl, COUNT(*)::int AS cnt
            FROM refresh_tokens r
            WHERE NOT EXISTS (SELECT 1 FROM users u WHERE u.id = r.user_id)
        """,
        "admin_audit_log.actor_id" to """
            SELECT 'audit_log(actor)' AS tbl, COUNT(*)::int AS cnt
            FROM admin_audit_log
            WHERE NOT EXISTS (SELECT 1 FROM users u WHERE u.id = actor_id)
        """,
        "admin_audit_log.target_id" to """
            SELECT 'audit_log(target)' AS tbl, COUNT(*)::int AS cnt
            FROM admin_audit_log
            WHERE target_id IS NOT NULL
              AND NOT EXISTS (SELECT 1 FROM users u WHERE u.id = target_id)
        """,
        "menu_reviews.student_id" to """
            SELECT 'menu_reviews' AS tbl, COUNT(*)::int AS cnt
            FROM menu_reviews
            WHERE NOT EXISTS (SELECT 1 FROM users u WHERE u.id = student_id)
        """,
        "announcements.user_id" to """
            SELECT 'announcements' AS tbl, COUNT(*)::int AS cnt
            FROM announcements
            WHERE NOT EXISTS (SELECT 1 FROM users u WHERE u.id = user_id)
        """,
        "complaints.student_id" to """
            SELECT 'complaints(student)' AS tbl, COUNT(*)::int AS cnt
            FROM complaints
            WHERE NOT EXISTS (SELECT 1 FROM users u WHERE u.id = student_id)
        """,
        "complaints.assigned_staff_id" to """
            SELECT 'complaints(staff)' AS tbl, COUNT(*)::int AS cnt
            FROM complaints
            WHERE assigned_staff_id IS NOT NULL
              AND NOT EXISTS (SELECT 1 FROM users u WHERE u.id = assigned_staff_id)
        """,
        "student_active_tokens.student_id" to """
            SELECT 'active_tokens' AS tbl, COUNT(*)::int AS cnt
            FROM student_active_tokens
            WHERE NOT EXISTS (SELECT 1 FROM users u WHERE u.id = student_id)
        """,
        "student_token_history.student_id" to """
            SELECT 'token_history' AS tbl, COUNT(*)::int AS cnt
            FROM student_token_history
            WHERE NOT EXISTS (SELECT 1 FROM users u WHERE u.id = student_id)
        """,
    )

    @Scheduled(cron = "0 7 6 * * ?")   // daily at 06:07 — off the :00 mark to spread load
    fun checkOrphans() {
        val violations = mutableListOf<String>()

        for ((label, sql) in QUERIES) {
            try {
                val count = jdbc.queryForObject(sql, Int::class.java) ?: 0
                if (count > 0) {
                    violations.add("$label → $count rows")
                }
            } catch (e: Exception) {
                log.warn("FK check failed for $label: ${e.message}")
            }
        }

        if (violations.isEmpty()) {
            log.debug("FK integrity check passed — 0 orphans across all tables")
            return
        }

        val message = buildString {
            appendLine("🖥️ <b>Server:</b> ${TelegramNotifier.escapeHtml(TelegramNotifier.serverName)}")
            appendLine("🚨 <b>FK Orphaned Rows Detected</b>")
            appendLine()
            violations.forEach { appendLine("• ${TelegramNotifier.escapeHtml(it)}") }
        }

        TelegramNotifier.init()
        TelegramNotifier.send(message)
        log.warn("FK integrity check found {} violations", violations.size)
    }
}
