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
            appendLine("🚨 *Application failed to start*")
            appendLine()
            appendLine("```")
            appendLine("Time:  ${timestamp()}")
            appendLine("Name: ${event.applicationContext?.id ?: "N/A"}")
            appendLine("Uptime: $uptime")
            appendLine("```")
            appendLine()
            appendLine("*Exception:* ${ex?.javaClass?.name ?: "Unknown"}")
            appendLine("*Message:* ${ex?.message ?: "—"}")
            ex?.cause?.let { cause ->
                appendLine()
                appendLine("*Caused by:*")
                appendLine("```")
                appendLine("${cause.javaClass.name}: ${cause.message ?: ""}")
                cause.stackTrace?.take(8)?.forEach { frame ->
                    appendLine("  at $frame")
                }
                appendLine("```")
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
