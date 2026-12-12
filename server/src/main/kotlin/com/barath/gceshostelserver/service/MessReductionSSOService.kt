package com.barath.gceshostelserver.service

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.security.SecureRandom
import java.time.Instant
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class MessReductionStudentSsoParams(
    val ts: String,
    val nonce: String,
    val regno: String,
    val sig: String
)

@Service
class MessReductionSSOService(
    @Value("\${app.messreduction.url:https://messreduction.gces.net.in}")
    messReductionUrl: String,
    @Value("\${app.messreduction.sso-secret:}")
    ssoSecret: String = ""
) {
    private val log = LoggerFactory.getLogger(MessReductionSSOService::class.java)

    val messReductionUrl: String = messReductionUrl.trim().trimEnd('/')
    private val secret: String = ssoSecret.trim()
    val isStudentSsoConfigured: Boolean = this.messReductionUrl.isNotBlank() && secret.isNotBlank()

    init {
        if (!isStudentSsoConfigured) {
            log.warn("Mess Reduction Student SSO is not configured. Set MESSREDUCTION_SSO_SECRET.")
        }
    }

    /** Signed v2 handoff for a staff member (users.id); MessReduction resolves their responsibilities centrally. */
    fun buildStaffSsoParams(userId: String): AppSsoParams {
        check(isStudentSsoConfigured) { "Mess Reduction SSO is not configured" }
        return AppSsoSigner.build(secret, AppSsoSigner.AUDIENCE_MESS_REDUCTION, userId.trim())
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
}
