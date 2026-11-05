package com.barath.gceshostelserver.service

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.security.SecureRandom
import java.time.Instant
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class HostelSsoParams(
    val ts: String,
    val nonce: String,
    val user: String,
    val sig: String
)

@Service
class NoDuePortalSSOService(
    @Value("\${app.nodue.url:https://nodue.gces.net.in}") portalUrl: String,
    @Value("\${HOSTEL_SSO_SECRET:}") ssoSecret: String
) {
    private val log = LoggerFactory.getLogger(NoDuePortalSSOService::class.java)

    val portalUrl: String = portalUrl.trim().trimEnd('/')
    private val secret: String = ssoSecret.trim()
    val isConfigured: Boolean = this.portalUrl.isNotBlank() && secret.isNotBlank()

    init {
        if (!isConfigured) {
            log.error("No Due Portal SSO is not configured. Set HOSTEL_SSO_SECRET and NODUE_PORTAL_URL.")
        }
    }

    fun buildHostelSsoParams(username: String = ""): HostelSsoParams {
        check(isConfigured) { "No Due Portal SSO is not configured" }
        return buildHostelSsoParams(
            username = username,
            ts = Instant.now().epochSecond.toString(),
            nonce = newNonce()
        )
    }

    fun buildHostelSsoParams(username: String, ts: String, nonce: String): HostelSsoParams {
        check(isConfigured) { "No Due Portal SSO is not configured" }
        val user = sanitizeUser(username)
        return HostelSsoParams(
            ts = ts,
            nonce = nonce,
            user = user,
            sig = sign(secret, ts, nonce, user)
        )
    }

    companion object {
        private const val MAX_USERNAME_LENGTH = 64
        private val USERNAME_DISALLOWED = Regex("[^A-Za-z0-9._@-]")
        private val secureRandom = SecureRandom()

        fun sign(secret: String, ts: String, nonce: String, user: String): String {
            val message = listOf("HOSTEL_SSO", ts, nonce, user).joinToString("\n")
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

        fun sanitizeUser(username: String): String =
            username.replace(USERNAME_DISALLOWED, "_").take(MAX_USERNAME_LENGTH)
    }
}
