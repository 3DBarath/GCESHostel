package com.barath.gceshostelserver.controller

import com.barath.common.dto.ApiResponse
import com.barath.gceshostelserver.service.notifications.NotificationCentreService
import com.fasterxml.jackson.databind.ObjectMapper
import jakarta.servlet.http.HttpServletRequest
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.security.MessageDigest
import java.time.Instant
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.abs

/**
 * Staff notices from Mess Reduction and Outpass. Every staff notification of those apps is
 * delivered only through the GCES Hostel app (inbox and phone push); tapping it opens the
 * app's website. Not a user endpoint: the sending app signs the body with its own shared
 * secret, chosen by X-Gces-App (MESS_REDUCTION or OUTPASS):
 *   X-Gces-Signature = hex(HMAC-SHA256(secret, "GCES_STAFF_NOTICE_V1\n" + ts + "\n" + body))
 * within two minutes of X-Gces-Timestamp. The body names the app again, and the people
 * (central user ids) to tell. A repeated notice (same dedupeKey) is stored once.
 */
@RestController
@RequestMapping("/api/internal")
class StaffNoticeController(
    @Value("\${app.messreduction.sso-secret:}") messReductionSecret: String,
    @Value("\${app.outpass.sso-secret:}") outpassSecret: String,
    private val notifications: NotificationCentreService,
    private val objectMapper: ObjectMapper
) {
    private val log = LoggerFactory.getLogger(javaClass)
    private val secrets = mapOf("MESS_REDUCTION" to messReductionSecret.trim(), "OUTPASS" to outpassSecret.trim())

    @PostMapping("/staff-notice")
    fun staffNotice(
        @RequestHeader("X-Gces-App", required = false) app: String?,
        @RequestHeader("X-Gces-Timestamp", required = false) ts: String?,
        @RequestHeader("X-Gces-Signature", required = false) sig: String?,
        request: HttpServletRequest
    ): ResponseEntity<ApiResponse<Int>> {
        val body = request.inputStream.use { String(it.readNBytes(MAX_BODY_BYTES), Charsets.UTF_8) }
        val appName = app?.trim()?.uppercase()
        val secret = secrets[appName].orEmpty()
        if (secret.isEmpty()) return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(ApiResponse.error("Not configured"))
        val epoch = ts?.trim()?.toLongOrNull()
        if (epoch == null || sig.isNullOrBlank() || abs(Instant.now().epochSecond - epoch) > WINDOW_SECONDS ||
            !MessageDigest.isEqual(sign(secret, ts.trim(), body).toByteArray(), sig.trim().lowercase().toByteArray())
        ) {
            log.warn("Staff notice from {} refused: missing, expired or wrong signature", appName)
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.error("Invalid signature"))
        }
        val n = try {
            objectMapper.readTree(body)
        } catch (e: Exception) {
            return ResponseEntity.badRequest().body(ApiResponse.error("The notice is not valid JSON"))
        }
        if (n.path("app").asText("").uppercase() != appName) {
            return ResponseEntity.badRequest().body(ApiResponse.error("The notice names another app"))
        }
        val userIds = n.path("userIds").mapNotNull { it.asText("").trim().takeIf(String::isNotEmpty) }.distinct().take(MAX_RECIPIENTS)
        val message = n.path("message").asText("").trim()
        val dedupe = n.path("dedupeKey").asText("").trim()
        if (userIds.isEmpty() || message.isEmpty() || dedupe.isEmpty()) {
            return ResponseEntity.badRequest().body(ApiResponse.error("userIds, message and dedupeKey are required"))
        }
        val title = n.path("title").asText("").trim().ifBlank { if (appName == "OUTPASS") "Outpass" else "Mess Reduction" }
        val delivered = notifications.sendStaffNotice(appName!!, userIds, title, message, "staff:${appName}:${sha(dedupe).take(40)}")
        return ResponseEntity.ok(ApiResponse.success("Delivered to $delivered staff", delivered))
    }

    companion object {
        const val PREFIX = "GCES_STAFF_NOTICE_V1"
        const val WINDOW_SECONDS = 120L
        const val MAX_BODY_BYTES = 16 * 1024
        const val MAX_RECIPIENTS = 200

        fun sign(secret: String, ts: String, body: String): String {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
            return mac.doFinal("$PREFIX\n$ts\n$body".toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 0xff) }
        }

        private fun sha(s: String) = MessageDigest.getInstance("SHA-256").digest(s.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }
}
