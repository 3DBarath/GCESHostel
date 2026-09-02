package com.barath.gceshostelserver.monitoring

import org.slf4j.LoggerFactory
import java.lang.management.ManagementFactory
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.ApplicationListener
import org.springframework.stereotype.Component
import java.net.InetAddress
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Listens for successful application startup and sends a notification to Telegram.
 *
 * This fires when the Spring context is fully refreshed and the server is ready
 * to serve requests — ideal for deployment/restart monitoring.
 */
@Component
class StartupListener : ApplicationListener<ApplicationReadyEvent> {

    private val log = LoggerFactory.getLogger(javaClass)
    private val fired = AtomicBoolean(false)

    override fun onApplicationEvent(event: ApplicationReadyEvent) {
        if (!fired.compareAndSet(false, true)) return

        TelegramNotifier.init()

        if (!TelegramNotifier.isConfigured) {
            log.info("StartupListener: TELEGRAM_BOT_TOKEN / TELEGRAM_CHAT_ID not set — skipping notification.")
            return
        }

        val pid = ProcessHandle.current().pid()
        val uptime = try {
            val start = ManagementFactory.getRuntimeMXBean().startTime
            val elapsed = System.currentTimeMillis() - start
            formatDuration(elapsed)
        } catch (_: Exception) { "unknown" }

        val hostname = try {
            InetAddress.getLocalHost().hostName
        } catch (_: Exception) { "unknown" }

        val env = System.getenv("SPRING_PROFILES_ACTIVE") ?: "default"

        val port = event.applicationContext.environment
            .getProperty("server.port", "8080")

        val msg = buildString {
            appendLine("🖥️ <b>Server:</b> ${TelegramNotifier.escapeHtml(TelegramNotifier.serverName)}")
            appendLine("✅ <b>Server started</b>")
            appendLine()
            appendLine("<pre>")
            appendLine(TelegramNotifier.escapeHtml("Time:     ${timestamp()}"))
            appendLine(TelegramNotifier.escapeHtml("Host:     $hostname"))
            appendLine(TelegramNotifier.escapeHtml("PID:      $pid"))
            appendLine(TelegramNotifier.escapeHtml("Port:     $port"))
            appendLine(TelegramNotifier.escapeHtml("Profile:  $env"))
            appendLine(TelegramNotifier.escapeHtml("Boot:     $uptime"))
            appendLine("</pre>")
        }

        TelegramNotifier.sendBlocking(msg)
        log.info("Startup notification sent to Telegram (PID {})", pid)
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
