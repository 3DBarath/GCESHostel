package com.barath.gceshostelserver.monitoring

import org.slf4j.LoggerFactory
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

/**
 * Sends messages to a Telegram chat via the Bot API.
 *
 * Used by both [TelegramLogbackAppender] and [StartupCrashListener].
 *
 * Configure via env vars or system properties (system prop wins):
 *   TELEGRAM_BOT_TOKEN  or  telegram.bot-token
 *   TELEGRAM_CHAT_ID    or  telegram.chat-id
 *
 * The chat ID can be a group chat (negative number) or a user chat.
 */
object TelegramNotifier {

    private val log = LoggerFactory.getLogger(javaClass)

    /** Token injected by Logback appender or Spring listener. */
    @Volatile
    var botToken: String? = null
        private set
    @Volatile
    var chatId: String? = null
        private set

    /** Server identifier configured via SERVER_NAME, SERVER_ID, or ENVIRONMENT env vars, defaulting to "SERVER-X". */
    @Volatile
    var serverName: String = resolveServerName()
        private set

    fun resolveServerName(): String {
        val env = System.getProperty("server.name")
            ?: System.getenv("SERVER_NAME")
            ?: System.getenv("SERVER_ID")
            ?: System.getenv("ENVIRONMENT")
        return if (!env.isNullOrBlank()) env.trim() else "SERVER-X"
    }

    /** Whether the notifier is configured (has token + chat). */
    val isConfigured: Boolean get() = !botToken.isNullOrBlank() && !chatId.isNullOrBlank()

    /** Whether we've emitted a "not configured" warning at least once. */
    private val warned = java.util.concurrent.atomic.AtomicBoolean(false)

    // ── Rate limiter ──────────────────────────────────────────────
    private val rateWindowMs = 30_000L       // 30 seconds per chat
    private val lastSent = AtomicLong(0)

    /**
     * Refresh credentials from env / system-properties.
     * Called once by Logback appender and once by Spring listener.
     */
    fun init() {
        val token = System.getProperty("telegram.bot-token")
            ?: System.getenv("TELEGRAM_BOT_TOKEN")
        val chat = System.getProperty("telegram.chat-id")
            ?: System.getenv("TELEGRAM_CHAT_ID")

        if (!token.isNullOrBlank()) botToken = token
        if (!chat.isNullOrBlank()) chatId = chat
        serverName = resolveServerName()
    }

    /**
     * Send a [text] message to Telegram.
     * Rate-limited to one message per 30 seconds.
     * Runs on a daemon thread; never blocks the caller for more than a millisecond.
     */
    fun send(text: String) {
        if (!checkConfigured()) return
        if (!rateLimitPass()) return

        executor.execute {
            try {
                doSend(text)
            } catch (e: Exception) {
                log.error("Telegram send failed: {}", e.message)
            }
        }
    }

    /** Synchronous send — blocks until delivered or failed. Use only from non-critical paths. */
    fun sendBlocking(text: String) {
        if (!checkConfigured()) return
        if (!rateLimitPass()) return
        try {
            doSend(text)
        } catch (e: Exception) {
            log.warn("Telegram send (blocking) failed: {}", e.message)
        }
    }

    // ── internals ─────────────────────────────────────────────────

    private fun checkConfigured(): Boolean {
        if (isConfigured) return true
        if (warned.compareAndSet(false, true)) {
            log.warn(
                "Telegram not configured. Set TELEGRAM_BOT_TOKEN and TELEGRAM_CHAT_ID " +
                    "env vars (or telegram.bot-token / telegram.chat-id system props)."
            )
        }
        return false
    }

    /** Returns true if this message should be sent (respects 30s rate limit). */
    private fun rateLimitPass(): Boolean {
        while (true) {
            val now = System.currentTimeMillis()
            val last = lastSent.get()
            if (now - last < rateWindowMs) return false
            if (lastSent.compareAndSet(last, now)) return true
        }
    }

    private fun doSend(text: String) {
        val token = botToken ?: return
        val cid = chatId ?: return

        val messageWithServer = if (text.contains("<b>Server:</b>")) {
            text
        } else {
            "🖥️ <b>Server:</b> ${escapeHtml(serverName)}\n$text"
        }

        val url = java.net.URI("https://api.telegram.org/bot$token/sendMessage").toURL()
        val body = buildString {
            append("chat_id="); append(urlEncode(cid))
            append("&parse_mode=HTML")
            append("&disable_web_page_preview=true")
            append("&text="); append(urlEncode(messageWithServer.take(4096)))
        }

        val conn = url.openConnection() as HttpURLConnection
        try {
            conn.apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                doOutput = true
                connectTimeout = 5000
                readTimeout = 5000
            }
            OutputStreamWriter(conn.outputStream).use { it.write(body) }

            val code = conn.responseCode
            if (code == 200) {
                conn.inputStream?.use { it.readBytes() }
            } else {
                val resp = conn.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
                log.debug("Telegram API responded {}: {}", code, resp.take(200))
            }
        } finally {
            conn.disconnect()
        }
    }

    /** Escapes standard HTML special characters (&, <, >) for Telegram HTML parse mode. */
    fun escapeHtml(s: String): String = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private fun urlEncode(s: String): String = URLEncoder.encode(s, "UTF-8")

    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "telegram-notifier").apply { isDaemon = true }
    }
}
