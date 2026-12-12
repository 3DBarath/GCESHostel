package com.barath.gceshostelserver.controller

import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.security.SsoRequestAuthenticator
import com.barath.gceshostelserver.service.AppSsoSigner
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam

/**
 * Opens Kaveri Outpass for the signed-in GCESHostel user (student or staff)
 * without a second login. Outpass verifies the signed handoff, then decides
 * from the central tables what the person may do there.
 *
 *   GET /api/auth/outpass-sso?ticket=<one-time ticket from POST /api/auth/sso-ticket>
 */
@Controller
@RequestMapping("/api/auth")
class OutpassSSOController(
    private val ssoRequestAuthenticator: SsoRequestAuthenticator,
    private val userRepository: UserRepository,
    @Value("\${app.outpass.url:}") outpassUrl: String,
    @Value("\${app.outpass.sso-secret:}") ssoSecret: String
) {
    private val log = LoggerFactory.getLogger(OutpassSSOController::class.java)
    private val baseUrl = outpassUrl.trim().trimEnd('/')
    private val secret = ssoSecret.trim()

    @GetMapping("/outpass-sso")
    fun outpassSso(
        @RequestParam(value = "ticket", required = false) ticket: String?,
        request: HttpServletRequest,
        response: HttpServletResponse
    ) {
        if (baseUrl.isBlank() || secret.isBlank()) {
            log.error("Outpass SSO requested but OUTPASS_URL / OUTPASS_SSO_SECRET are not configured")
            response.status = HttpServletResponse.SC_SERVICE_UNAVAILABLE
            response.contentType = "text/plain;charset=UTF-8"
            response.writer.write("Outpass sign-in is not configured on this server.")
            return
        }

        val userId = ssoRequestAuthenticator.resolveUserId(ticket, null, request, allowQueryToken = false)
        val user = userId?.let { userRepository.findById(it).orElse(null) }
        if (user == null || !user.isEnabled) {
            log.warn("Outpass SSO rejected (invalid ticket, or missing/disabled user {})", userId)
            response.sendRedirect("$baseUrl/?sso_error=unauthorized")
            return
        }

        val params = AppSsoSigner.build(secret, AppSsoSigner.AUDIENCE_OUTPASS, user.id)
        response.status = HttpServletResponse.SC_OK
        response.setHeader("Cache-Control", "no-store")
        response.setHeader("Referrer-Policy", "no-referrer")
        response.contentType = "text/html;charset=UTF-8"
        response.writer.write(AppSsoSigner.renderForm("$baseUrl/api/auth/hostel-sso", "Kaveri Outpass", params))
    }

    /** Lets clients show the Outpass link only when this server can hand off to it. */
    @GetMapping("/outpass-available")
    @org.springframework.web.bind.annotation.ResponseBody
    fun outpassAvailable(): Map<String, Any> = mapOf(
        "available" to (baseUrl.isNotBlank() && secret.isNotBlank()),
        "url" to baseUrl
    )
}
