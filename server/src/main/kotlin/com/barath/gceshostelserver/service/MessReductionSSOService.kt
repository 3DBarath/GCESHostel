package com.barath.gceshostelserver.service

import com.fasterxml.jackson.databind.ObjectMapper
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.security.SecureRandom
import java.time.Duration
import java.time.Instant
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class MessReductionAuthResult(
    val success: Boolean,
    val token: String? = null,
    val username: String? = null,
    val role: String? = null,
    val errorMessage: String? = null
)

data class MessReductionStudentSsoParams(
    val ts: String,
    val nonce: String,
    val regno: String,
    val sig: String
)

@Service
class MessReductionSSOService(
    private val objectMapper: ObjectMapper,
    @Value("\${app.messreduction.url:https://messreduction.gces.net.in}")
    messReductionUrl: String,
    @Value("\${app.messreduction.staff-username:office}")
    private val defaultUsername: String,
    @Value("\${app.messreduction.staff-password:REDACTED_STAFF_PASSWORD}")
    private val defaultPassword: String,
    @Value("\${app.messreduction.staff-role:Office}")
    private val defaultRole: String,
    @Value("\${app.messreduction.sso-secret:}")
    ssoSecret: String = ""
) {
    private val log = LoggerFactory.getLogger(MessReductionSSOService::class.java)

    val messReductionUrl: String = messReductionUrl.trim().trimEnd('/')
    private val secret: String = ssoSecret.trim()
    val isStudentSsoConfigured: Boolean = this.messReductionUrl.isNotBlank() && secret.isNotBlank()

    private val httpClient: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5))
        .build()

    init {
        if (!isStudentSsoConfigured) {
            log.warn("Mess Reduction Student SSO is not configured. Set MESSREDUCTION_SSO_SECRET.")
        }
    }

    fun buildStudentSsoParams(regno: String): MessReductionStudentSsoParams {
        check(isStudentSsoConfigured) { "Mess Reduction Student SSO is not configured" }
        return buildStudentSsoParams(
            regno = regno,
            ts = Instant.now().epochSecond.toString(),
            nonce = newNonce()
        )
    }

    fun buildStudentSsoParams(regno: String, ts: String, nonce: String): MessReductionStudentSsoParams {
        check(isStudentSsoConfigured) { "Mess Reduction Student SSO is not configured" }
        val sanitizedRegno = sanitizeRegno(regno)
        require(sanitizedRegno.isNotBlank()) { "Student register number must not be blank" }
        return MessReductionStudentSsoParams(
            ts = ts,
            nonce = nonce,
            regno = sanitizedRegno,
            sig = sign(secret, ts, nonce, sanitizedRegno)
        )
    }

    companion object {
        private const val MAX_REGNO_LENGTH = 64
        private val REGNO_DISALLOWED = Regex("[^A-Za-z0-9._@-]")
        private val secureRandom = SecureRandom()

        fun sign(secret: String, ts: String, nonce: String, regno: String): String {
            val message = listOf("HOSTEL_STUDENT_SSO", ts, nonce, regno).joinToString("\n")
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
            return mac.doFinal(message.toByteArray(Charsets.UTF_8)).joinToString("") { byte ->
                "%02x".format(byte.toInt() and 0xff)
            }
        }

        fun newNonce(): String {
            val bytes = ByteArray(24)
            secureRandom.nextBytes(bytes)
            return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        }

        fun sanitizeRegno(regno: String): String =
            regno.trim().replace(REGNO_DISALLOWED, "_").take(MAX_REGNO_LENGTH)
    }

    fun authenticateStaff(): MessReductionAuthResult {
        if (defaultUsername.isBlank() || defaultPassword.isBlank()) {
            log.error("Mess Reduction staff credentials not configured.")
            return MessReductionAuthResult(
                success = false,
                errorMessage = "Mess Reduction credentials not configured"
            )
        }

        try {
            val payload = mapOf(
                "userName" to defaultUsername,
                "password" to defaultPassword,
                "role" to defaultRole
            )
            val jsonPayload = objectMapper.writeValueAsString(payload)

            val request = HttpRequest.newBuilder()
                .uri(URI.create("$messReductionUrl/api/staff/login"))
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(10))
                .POST(HttpRequest.BodyPublishers.ofString(jsonPayload))
                .build()

            val response = httpClient.send(request, HttpResponse.BodyHandlers.ofString())

            if (response.statusCode() != 200) {
                log.error("Mess Reduction staff login failed with status {}: {}", response.statusCode(), response.body())
                return MessReductionAuthResult(
                    success = false,
                    errorMessage = "Login failed with status ${response.statusCode()}"
                )
            }

            val jsonNode = objectMapper.readTree(response.body())
            val token = jsonNode.path("token").asText(null)
            val username = jsonNode.path("username").asText(defaultUsername)
            val role = jsonNode.path("role").asText(defaultRole)

            if (token.isNullOrBlank()) {
                log.error("Mess Reduction login response missing token: {}", response.body())
                return MessReductionAuthResult(
                    success = false,
                    errorMessage = "Login response missing token"
                )
            }

            return MessReductionAuthResult(
                success = true,
                token = token,
                username = username,
                role = role
            )
        } catch (e: Exception) {
            log.error("Exception during Mess Reduction SSO login: {}", e.message, e)
            return MessReductionAuthResult(
                success = false,
                errorMessage = e.message
            )
        }
    }
}
