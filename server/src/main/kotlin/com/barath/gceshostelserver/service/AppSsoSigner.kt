package com.barath.gceshostelserver.service

import org.springframework.web.util.HtmlUtils
import java.security.SecureRandom
import java.time.Instant
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** Signed parameters handed from GCESHostel to another hostel application. */
data class AppSsoParams(
    val ts: String,
    val nonce: String,
    val uid: String,
    val sig: String
)

/**
 * Version 2 of the hostel single sign-on handoff, used for every user kind
 * (students and staff) of Kaveri Outpass and for MessReduction staff.
 *
 *   sig = hex(HMAC-SHA256(secret, "GCES_APP_SSO_V2\n" + audience + "\n" + ts + "\n" + nonce + "\n" + uid))
 *
 * uid is the GCESHostel users.id. The audience stops a handoff signed for one
 * application from being replayed against another that shares the secret,
 * and the prefix keeps it distinct from the v1 student handoff.
 * Receivers must check |now - ts| within a short window and reject reused nonces.
 */
object AppSsoSigner {
    const val AUDIENCE_OUTPASS = "OUTPASS"
    const val AUDIENCE_MESS_REDUCTION = "MESS_REDUCTION"

    private const val PREFIX = "GCES_APP_SSO_V2"
    private val secureRandom = SecureRandom()

    fun sign(secret: String, audience: String, ts: String, nonce: String, uid: String): String {
        val message = listOf(PREFIX, audience, ts, nonce, uid).joinToString("\n")
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        return mac.doFinal(message.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    fun build(secret: String, audience: String, uid: String): AppSsoParams {
        require(secret.isNotBlank()) { "SSO secret is not configured" }
        require(uid.isNotBlank()) { "User id must not be blank" }
        val ts = Instant.now().epochSecond.toString()
        val bytes = ByteArray(24).also { secureRandom.nextBytes(it) }
        val nonce = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        return AppSsoParams(ts = ts, nonce = nonce, uid = uid, sig = sign(secret, audience, ts, nonce, uid))
    }

    /** Auto-submitting HTML form that POSTs the handoff to [actionUrl]. */
    fun renderForm(actionUrl: String, appLabel: String, params: AppSsoParams): String {
        val action = HtmlUtils.htmlEscape(actionUrl)
        val label = HtmlUtils.htmlEscape(appLabel)
        return """
            <!doctype html>
            <html><head><meta charset="utf-8"><meta name="referrer" content="no-referrer"><title>Opening $label…</title></head>
            <body>
              <form id="sso" method="POST" action="$action">
                <input type="hidden" name="ts" value="${HtmlUtils.htmlEscape(params.ts)}">
                <input type="hidden" name="nonce" value="${HtmlUtils.htmlEscape(params.nonce)}">
                <input type="hidden" name="uid" value="${HtmlUtils.htmlEscape(params.uid)}">
                <input type="hidden" name="sig" value="${HtmlUtils.htmlEscape(params.sig)}">
                <noscript><button type="submit">Continue to $label</button></noscript>
              </form>
              <script>document.getElementById("sso").submit();</script>
            </body></html>
        """.trimIndent()
    }
}
