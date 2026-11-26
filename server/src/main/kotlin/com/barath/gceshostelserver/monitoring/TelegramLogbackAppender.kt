package com.barath.gceshostelserver.monitoring

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.classic.spi.StackTraceElementProxy
import ch.qos.logback.core.AppenderBase
import ch.qos.logback.core.status.InfoStatus
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Logback appender that keeps a rolling ring buffer of recent log events
 * and sends notifications to Telegram when ERROR or FATAL events occur.
 *
 * ## What it does
 * - Maintains an in-memory ring buffer of the last N log entries (default 50)
 * - On WARN / ERROR / FATAL: sends the recent log context + the triggering
 *   event to Telegram asynchronously
 * - Rate-limited to 1 message per 30 seconds to avoid spam
 *
 * ## Configuration
 *
 * Add to `logback-spring.xml`:
 * ```xml
 * <appender name="TELEGRAM" class="com.barath.gceshostelserver.monitoring.TelegramLogbackAppender">
 *     <!-- Optional: override ring buffer size (default 50) -->
 *     <ringBufferSize>80</ringBufferSize>
 *     <!-- Optional: minimum level to trigger a notification (default WARN) -->
 *     <triggerLevel>WARN</triggerLevel>
 * </appender>
 * ...
 * <root level="INFO">
 *     <appender-ref ref="TELEGRAM"/>
 * </root>
 * ```
 *
 * Requires env vars:
 *   `TELEGRAM_BOT_TOKEN` — your Telegram bot token
 *   `TELEGRAM_CHAT_ID`   — chat ID to send messages to
 */
class TelegramLogbackAppender : AppenderBase<ILoggingEvent>() {

    companion object {
        private val log: Logger = LoggerFactory.getLogger(TelegramLogbackAppender::class.java)
    }

    /** Number of recent log lines to keep in the ring buffer. */
    var ringBufferSize: Int = 50
        set(value) { if (value in 16..500) field = value }

    /** Minimum level that triggers a notification (ERROR or FATAL). */
    var triggerLevel: String = "ERROR"

    // Loggers whose events never trigger a Telegram notification (self-amplifying loop:
    // Telegram sends a notification for an error, whose own failure then errors again).
    private val ignoreLoggers = setOf(
        "com.barath.gceshostelserver.monitoring.TelegramNotifier",
        "com.barath.gceshostelserver.monitoring.TelegramLogbackAppender"
    )

    // ── ring buffer ────────────────────────────────────────────────
    private var buffer: Array<ILoggingEvent?> = emptyArray()
    private var cursor = 0
    private val lock = Any()

    // ── resolved trigger level ─────────────────────────────────────
    private var resolvedTrigger: Level = Level.WARN

    override fun start() {
        // resolve trigger level
        resolvedTrigger = when (triggerLevel.uppercase()) {
            "ERROR" -> Level.ERROR
            "FATAL" -> Level.ERROR   // Logback doesn't have FATAL in Level; map to ERROR
            "WARN"  -> Level.WARN
            else    -> Level.WARN
        }

        // read credentials from env / system props
        TelegramNotifier.init()

        // validate buffer size and allocate AFTER Joran sets ringBufferSize
        if (ringBufferSize < 16) ringBufferSize = 16
        if (ringBufferSize > 500) ringBufferSize = 500
        synchronized(lock) {
            buffer = arrayOfNulls(ringBufferSize)
            cursor = 0
        }

        super.start()
        addStatus(InfoStatus("TelegramLogbackAppender started (trigger=$triggerLevel, buffer=$ringBufferSize)", this))
    }

    override fun append(event: ILoggingEvent) {
        if (!isStarted) return

        // store in ring buffer
        synchronized(lock) {
            if (buffer.isEmpty()) return
            buffer[cursor] = event
            cursor = (cursor + 1) % buffer.size
        }

        // check if this event should trigger a notification
        val self = event.loggerName in ignoreLoggers
        if (!self && event.level.isGreaterOrEqual(resolvedTrigger)) {
            notifyForEvent(event)
        }
    }

    private fun notifyForEvent(event: ILoggingEvent) {
        log.warn("Telegram notification triggered for {}: {}", event.level, event.formattedMessage.take(120))
        val recent = getRecentLines(20)  // last 20 lines for context

        val message = buildString {
            appendLine("🖥️ <b>Server:</b> ${TelegramNotifier.escapeHtml(TelegramNotifier.serverName)}")
            appendLine("⚠️ <b>${getLabel(event.level)}</b> — ${TelegramNotifier.escapeHtml(event.loggerName.takeLast(40))}")
            appendLine()
            appendLine("<pre>")
            appendLine(TelegramNotifier.escapeHtml(event.formattedMessage))
            event.throwableProxy?.let { tp: ch.qos.logback.classic.spi.IThrowableProxy ->
                appendLine()
                appendLine(TelegramNotifier.escapeHtml(tp.className + ": " + (tp.message ?: "")))
                val frames = tp.stackTraceElementProxyArray
                if (frames != null) {
                    frames.take(12).forEach { frame: StackTraceElementProxy ->
                        appendLine(TelegramNotifier.escapeHtml("  at " + frame.stackTraceElement.toString()))
                    }
                }
            }
            appendLine("</pre>")
            if (recent.isNotEmpty()) {
                appendLine()
                appendLine("<b>Recent logs:</b>")
                appendLine("<pre>")
                appendLine(TelegramNotifier.escapeHtml(recent))
                appendLine("</pre>")
            }
        }

        TelegramNotifier.send(message)
    }

    /**
     * Returns the last [n] log lines from the ring buffer (excluding the
     * triggering event itself), formatted as "HH:mm:ss LEVEL [logger] message".
     */
    private fun getRecentLines(n: Int): String {
        val lines = mutableListOf<String>()
        synchronized(lock) {
            val cap = buffer.size
            if (cap == 0) return@getRecentLines ""
            val total = buffer.count { it != null }
            val count = minOf(n, total)
            if (count == 0) return@getRecentLines ""

            // walk backwards from cursor
            val startIdx = (cursor - 1 + cap) % cap
            var i = startIdx
            var collected = 0
            while (collected < count) {
                val ev = buffer[i] ?: break
                if (ev !== buffer[startIdx]
                    || total == 1) {  // skip the trigger event if we have others
                    lines.add(formatEvent(ev))
                    collected++
                }
                i = (i - 1 + cap) % cap
                if (i == startIdx) break
            }
        }
        // we walked backwards, so reverse
        return lines.reversed().joinToString("\n")
    }

    private fun formatEvent(event: ILoggingEvent): String {
        val time = DateTimeFormatter.ofPattern("HH:mm:ss")
            .withZone(ZoneId.systemDefault())
            .format(Instant.ofEpochMilli(event.timeStamp))
        val level = event.level.toString().padEnd(5)
        val logger = event.loggerName.takeLast(30)
        return "$time $level [$logger] ${event.formattedMessage}"
    }

    private fun getLabel(level: Level): String = when (level.levelInt) {
        Level.ERROR_INT -> "ERROR"
        Level.WARN_INT  -> "WARN"
        else            -> "LOG"
    }
}
