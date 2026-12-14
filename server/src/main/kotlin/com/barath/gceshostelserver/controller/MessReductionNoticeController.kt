package com.barath.gceshostelserver.controller

import com.barath.common.dto.ApiResponse
import com.barath.gceshostelserver.service.notifications.NotificationCentreService
import com.fasterxml.jackson.databind.ObjectMapper
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import jakarta.servlet.http.HttpServletRequest
import java.security.MessageDigest
import java.time.Instant
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.abs

/**
 * Receives a student's Mess Reduction notice from the Mess Reduction server and puts it in
 * the student's GCES Hostel inbox, with a phone push. Not a user endpoint: it accepts only
 * requests signed with the shared Mess Reduction secret
 *   X-Gces-Signature = hex(HMAC-SHA256(secret, "MR_STUDENT_NOTICE_V1\n" + ts + "\n" + body))
 * within two minutes of X-Gces-Timestamp. A repeated notice is stored once.
 */
@RestController
@RequestMapping("/api/internal/mess-reduction")
class MessReductionNoticeController(
    @Value("\${app.messreduction.sso-secret:}") secret: String,
    private val notifications: NotificationCentreService,
    private val objectMapper: ObjectMapper
) {
    private val log = LoggerFactory.getLogger(javaClass)
    private val secret = secret.trim()

    @PostMapping("/student-notice")
    fun studentNotice(
        @RequestHeader("X-Gces-Timestamp", required = false) ts: String?,
        @RequestHeader("X-Gces-Signature", required = false) sig: String?,
        request: HttpServletRequest
    ): ResponseEntity<ApiResponse<Boolean>> {
        // The raw bytes, exactly as signed (a JSON converter would reject or reshape them).
        val body = request.inputStream.use { String(it.readNBytes(MAX_BODY_BYTES), Charsets.UTF_8) }
        if (secret.isEmpty()) return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(ApiResponse.error("Not configured"))
        val epoch = ts?.trim()?.toLongOrNull()
        if (epoch == null || sig.isNullOrBlank() || abs(Instant.now().epochSecond - epoch) > WINDOW_SECONDS ||
            !MessageDigest.isEqual(sign(secret, ts.trim(), body).toByteArray(), sig.trim().lowercase().toByteArray())
        ) {
            log.warn("Mess Reduction notice refused: missing, expired or wrong signature")
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.error("Invalid signature"))
        }
        val n = try {
            objectMapper.readTree(body)
        } catch (e: Exception) {
            return ResponseEntity.badRequest().body(ApiResponse.error("The notice is not valid JSON"))
        }
        val registerNo = n.path("registerNo").asText("").trim()
        val message = n.path("message").asText("").trim()
        if (registerNo.isEmpty() || message.isEmpty()) {
            return ResponseEntity.badRequest().body(ApiResponse.error("registerNo and message are required"))
        }
        val kind = n.path("kind").asText("UPDATE").take(24)
        val formId = n.path("formId").takeIf { it.isNumber }?.asLong()
        val title = n.path("title").asText("").ifBlank { "Mess Reduction" }
        // One notice per request, kind and text: a resend changes nothing.
        val key = "mr:${formId ?: 0}:$kind:${sha(message).take(16)}:$registerNo"
        val delivered = notifications.sendMessReductionNotice(registerNo, title, message, key)
        return ResponseEntity.ok(ApiResponse.success(if (delivered) "Delivered" else "No such student", delivered))
    }

    companion object {
        const val PREFIX = "MR_STUDENT_NOTICE_V1"
        const val WINDOW_SECONDS = 120L
        const val MAX_BODY_BYTES = 16 * 1024

        fun sign(secret: String, ts: String, body: String): String {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
            return mac.doFinal("$PREFIX\n$ts\n$body".toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 0xff) }
        }

        private fun sha(s: String) = MessageDigest.getInstance("SHA-256").digest(s.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }
}
