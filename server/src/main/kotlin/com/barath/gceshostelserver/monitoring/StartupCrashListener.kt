package com.barath.gceshostelserver.monitoring

import org.slf4j.LoggerFactory
import java.lang.management.ManagementFactory
import org.springframework.boot.context.event.ApplicationFailedEvent
import org.springframework.context.ApplicationListener
import org.springframework.stereotype.Component
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Listens for startup failures (boot crashes) and sends a notification to Telegram.
 *
 * This catches cases where the Spring context fails to refresh — e.g., DB
 * connection issues, missing config, bean creation errors.
 *
 * Configure via env vars:
 *   `TELEGRAM_BOT_TOKEN` — your Telegram bot token
 *   `TELEGRAM_CHAT_ID`   — chat ID to send messages to
 */
@Component
class StartupCrashListener : ApplicationListener<ApplicationFailedEvent> {

    private val log = LoggerFactory.getLogger(javaClass)
    private val fired = AtomicBoolean(false)

    override fun onApplicationEvent(event: ApplicationFailedEvent) {
        // Only fire once per JVM lifecycle (Spring may fire this multiple times)
        if (!fired.compareAndSet(false, true)) return

        TelegramNotifier.init()

        if (!TelegramNotifier.isConfigured) {
            log.warn(
                "StartupCrashListener: TELEGRAM_BOT_TOKEN / TELEGRAM_CHAT_ID not set — " +
                    "skipping alert."
            )
            return
        }

        val ex = event.exception
        val uptime = try {
            val start = ManagementFactory.getRuntimeMXBean().startTime
            val elapsed = System.currentTimeMillis() - start
            formatDuration(elapsed)
        } catch (_: Exception) { "unknown" }

        val msg = buildString {
            appendLine("🖥️ <b>Server:</b> ${TelegramNotifier.escapeHtml(TelegramNotifier.serverName)}")
            appendLine("🚨 <b>Application failed to start</b>")
            appendLine()
            appendLine("<pre>")
            appendLine(TelegramNotifier.escapeHtml("Time:   ${timestamp()}"))
            appendLine(TelegramNotifier.escapeHtml("Name:   ${event.applicationContext?.id ?: "N/A"}"))
            appendLine(TelegramNotifier.escapeHtml("Uptime: $uptime"))
            appendLine("</pre>")
            appendLine()
            appendLine("<b>Exception:</b> ${TelegramNotifier.escapeHtml(ex?.javaClass?.name ?: "Unknown")}")
            appendLine("<b>Message:</b> ${TelegramNotifier.escapeHtml(ex?.message ?: "—")}")
            ex?.cause?.let { cause ->
                appendLine()
                appendLine("<b>Caused by:</b>")
                appendLine("<pre>")
                appendLine(TelegramNotifier.escapeHtml("${cause.javaClass.name}: ${cause.message ?: ""}"))
                cause.stackTrace?.take(8)?.forEach { frame ->
                    appendLine(TelegramNotifier.escapeHtml("  at $frame"))
                }
                appendLine("</pre>")
            }
        }

        TelegramNotifier.sendBlocking(msg)
        log.warn("Startup crash alert sent to Telegram")
    }

    private fun timestamp(): String =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z")
            .withZone(ZoneId.systemDefault())
            .format(Instant.now())

    private fun formatDuration(ms: Long): String {
        val sec = ms / 1000
        val min = sec / 60
        return if (min > 0) "${min}m ${sec % 60}s" else "${sec}s"
    }
}
