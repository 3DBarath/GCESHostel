package com.barath.gceshostelserver

import com.barath.gceshostelserver.monitoring.TelegramNotifier
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.scheduling.annotation.EnableAsync
import org.springframework.scheduling.annotation.EnableScheduling
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@SpringBootApplication
@EnableScheduling
@EnableAsync
class GcesHostelServerApplication

fun main(args: Array<String>) {
    val log = LoggerFactory.getLogger("GcesHostelServerApplication")

    // ── Catch uncaught exceptions in any thread ──────────────────
    Thread.setDefaultUncaughtExceptionHandler { thread, ex ->
        log.error("Uncaught exception in thread [${thread.name}]: ${ex.message}", ex)
        TelegramNotifier.send(
            buildString {
                appendLine("🖥️ <b>Server:</b> ${TelegramNotifier.escapeHtml(TelegramNotifier.serverName)}")
                appendLine("💥 <b>Uncaught Exception</b>")
                appendLine("Thread: ${TelegramNotifier.escapeHtml(thread.name)}")
                appendLine("<pre>")
                appendLine(TelegramNotifier.escapeHtml("${ex.javaClass.name}: ${ex.message ?: ""}"))
                ex.stackTrace?.take(12)?.forEach { appendLine(TelegramNotifier.escapeHtml("  at $it")) }
                appendLine("</pre>")
            }
        )
    }

    // ── Shutdown hook — fires on SIGTERM, OOM, or JVM exit ──────
    Runtime.getRuntime().addShutdownHook(Thread({
        TelegramNotifier.init()
        if (TelegramNotifier.isConfigured) {
            val now = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z")
                .withZone(ZoneId.systemDefault())
                .format(Instant.now())
            TelegramNotifier.sendBlocking(
                buildString {
                    appendLine("🖥️ <b>Server:</b> ${TelegramNotifier.escapeHtml(TelegramNotifier.serverName)}")
                    appendLine("🛑 <b>Server stopped</b>")
                    appendLine("Time: ${TelegramNotifier.escapeHtml(now)}")
                    appendLine("PID: ${ProcessHandle.current().pid()}")
                }
            )
        }
    }, "shutdown-telegram"))

    // ── Boot ──────────────────────────────────────
    runApplication<GcesHostelServerApplication>(*args)
}