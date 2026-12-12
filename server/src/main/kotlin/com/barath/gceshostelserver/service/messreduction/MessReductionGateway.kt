package com.barath.gceshostelserver.service.messreduction

import com.barath.gceshostelserver.service.AppSsoSigner
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Service
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap

/** What Mess Reduction answered, passed on to the app with the same status and message. */
class MessReductionCallException(val status: HttpStatus, message: String) : RuntimeException(message)

/**
 * The GCES Hostel app's way into Mess Reduction (stage 1 of bringing Mess Reduction
 * into the GCESHostel server).
 *
 * The app calls only this server, with the student's own GCESHostel session. This
 * server asks Mess Reduction for a session for that student (signed server to server,
 * audience MESS_REDUCTION_STUDENT_APP) and makes a fixed set of calls with it. The
 * student is always the one signed in here: the app never names a student.
 *
 * Every rule (dates, the holiday deduction, limits, one open request, the approval
 * chain, staff notifications) stays in Mess Reduction, so nothing is decided twice.
 * Moving those rules into this server is the next stage; the app does not change then.
 */
@Service
class MessReductionGateway(
    @Value("\${app.messreduction.api-url:}") apiUrl: String,
    @Value("\${app.messreduction.url:}") publicUrl: String,
    @Value("\${app.messreduction.sso-secret:}") secret: String,
    private val objectMapper: ObjectMapper,
    private val jdbc: NamedParameterJdbcTemplate
) {
    private val log = LoggerFactory.getLogger(javaClass)
    private val base = apiUrl.ifBlank { publicUrl }.trim().trimEnd('/')
    private val secret = secret.trim()
    private val http: HttpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()
    private val sessions = ConcurrentHashMap<String, MrSession>()

    data class MrSession(val token: String, val studentId: Long, val onboardingRequired: Boolean, val expiresAt: Instant)

    fun isConfigured() = base.isNotEmpty() && secret.isNotEmpty()

    private fun isStudent(userId: String): Boolean =
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM students WHERE user_id = :id)",
            MapSqlParameterSource("id", userId), Boolean::class.java
        ) == true

    /** The student's Mess Reduction session, reused until a minute before it expires. */
    fun session(userId: String, fresh: Boolean = false): MrSession {
        if (!isConfigured()) throw MessReductionCallException(HttpStatus.SERVICE_UNAVAILABLE, "Mess Reduction is not set up on this server.")
        // Only accounts with a student record; staff roles rank above student roles, so the role cannot tell.
        if (!isStudent(userId)) throw MessReductionCallException(HttpStatus.FORBIDDEN, "Mess Reduction requests are for students.")
        if (!fresh) sessions[userId]?.takeIf { it.expiresAt.isAfter(Instant.now().plusSeconds(60)) }?.let { return it }
        val p = AppSsoSigner.build(secret, AUDIENCE, userId)
        val body = objectMapper.writeValueAsString(mapOf("ts" to p.ts, "nonce" to p.nonce, "uid" to p.uid, "sig" to p.sig))
        val res = send(HttpRequest.newBuilder(URI.create("$base/api/auth/hostel-app-session"))
            .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)))
        if (res.statusCode() != 200) {
            sessions.remove(userId)
            val node = parse(res.body())
            val code = node?.path("code")?.asText("") ?: ""
            val message = when (code) {
                "sso_setup_required" -> "Finish setting up your GCES Hostel account first."
                "sso_account_disabled" -> node?.path("message")?.asText()?.takeIf { it.isNotBlank() } ?: "Your hostel account is disabled."
                "sso_not_student" -> "Mess Reduction requests are for students."
                "sso_user_not_found" -> "Your account was not found in the hostel records."
                else -> "Mess Reduction could not be opened right now. Try again in a minute."
            }
            if (code.isEmpty() || code == "sso_invalid_signature" || code == "sso_not_configured") {
                log.error("Mess Reduction refused the app session for user {}: {} {}", userId, res.statusCode(), code)
            }
            throw MessReductionCallException(if (code.isEmpty()) HttpStatus.BAD_GATEWAY else HttpStatus.FORBIDDEN, message)
        }
        val auth = parse(res.body()) ?: throw MessReductionCallException(HttpStatus.BAD_GATEWAY, "Mess Reduction sent an unreadable answer.")
        val token = auth.path("token").asText()
        val session = MrSession(token, auth.path("studentId").asLong(), auth.path("onboardingRequired").asBoolean(false), expiry(token))
        sessions[userId] = session
        return session
    }

    fun forget(userId: String) {
        sessions.remove(userId)
    }

    /**
     * One call to Mess Reduction for the signed-in student. [path] may contain {sid}, which
     * becomes the student's Mess Reduction id from the session. A refused session (for
     * example after a password change) is renewed once.
     */
    fun call(userId: String, method: String, path: String, body: Any? = null): JsonNode? {
        var s = session(userId)
        var res = request(s, method, path, body)
        if (res.statusCode() == 401) {
            s = session(userId, fresh = true)
            res = request(s, method, path, body)
        }
        val node = parse(res.body())
        if (res.statusCode() in 200..299) return node
        val status = HttpStatus.resolve(res.statusCode()) ?: HttpStatus.BAD_GATEWAY
        val message = node?.path("message")?.asText()?.takeIf { it.isNotBlank() }
            ?: node?.path("error")?.asText()?.takeIf { it.isNotBlank() }
            ?: if (status.is5xxServerError) "Mess Reduction could not complete this. Try again in a minute." else "The request was refused."
        if (status.is5xxServerError) log.warn("Mess Reduction {} {} answered {}", method, path, res.statusCode())
        throw MessReductionCallException(if (status.is5xxServerError) HttpStatus.BAD_GATEWAY else status, message)
    }

    private fun request(s: MrSession, method: String, path: String, body: Any?): HttpResponse<String> {
        val uri = URI.create(base + path.replace("{sid}", s.studentId.toString()))
        val publisher = if (body == null) HttpRequest.BodyPublishers.noBody()
        else HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body))
        val b = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(20))
            .header("Authorization", "Bearer ${s.token}").header("Accept", "application/json")
            .method(method, publisher)
        if (body != null) b.header("Content-Type", "application/json")
        return send(b)
    }

    private fun send(b: HttpRequest.Builder): HttpResponse<String> = try {
        http.send(b.timeout(Duration.ofSeconds(20)).build(), HttpResponse.BodyHandlers.ofString())
    } catch (e: Exception) {
        if (e is InterruptedException) Thread.currentThread().interrupt()
        log.warn("Mess Reduction is not reachable at {}: {}", base, e.message)
        throw MessReductionCallException(HttpStatus.SERVICE_UNAVAILABLE, "Mess Reduction is not reachable right now. Try again in a few minutes.")
    }

    private fun parse(text: String?): JsonNode? =
        if (text.isNullOrBlank()) null else try { objectMapper.readTree(text) } catch (e: Exception) { null }

    /** The token's own expiry (read, not verified: it came straight from Mess Reduction). */
    private fun expiry(token: String): Instant = try {
        val payload = String(Base64.getUrlDecoder().decode(token.split(".")[1]))
        Instant.ofEpochSecond(objectMapper.readTree(payload).path("exp").asLong())
    } catch (e: Exception) {
        Instant.now().plusSeconds(600)
    }

    companion object {
        const val AUDIENCE = "MESS_REDUCTION_STUDENT_APP"
    }
}
