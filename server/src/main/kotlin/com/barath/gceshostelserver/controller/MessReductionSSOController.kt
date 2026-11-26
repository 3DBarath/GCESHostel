package com.barath.gceshostelserver.controller

import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.repository.SessionRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.security.JwtUtils
import com.barath.gceshostelserver.service.MessReductionSSOService
import com.barath.gceshostelserver.service.MessReductionStudentSsoParams
import com.barath.gceshostelserver.service.SsoTicketService
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.util.HtmlUtils
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

@Controller
@RequestMapping("/api/auth")
class MessReductionSSOController(
    private val jwtUtils: JwtUtils,
    private val messReductionSSOService: MessReductionSSOService,
    private val ssoTicketService: SsoTicketService,
    private val userRepository: UserRepository,
    private val sessionRepository: SessionRepository,
    @Value("\${app.messreduction.url:https://messreduction.gces.net.in}")
    private val messReductionUrl: String,
    @Value("\${app.messreduction.cookie-domain:.gces.net.in}")
    private val cookieDomain: String
) {
    private val log = LoggerFactory.getLogger(MessReductionSSOController::class.java)

    private val staffSsoRoles = setOf(
        "STAFF_ADMIN", "STAFF_WARDEN", "STAFF_MAINTENANCE", "STAFF_MESS", "DEV_ADMIN"
    )

    @GetMapping("/messreduction-sso")
    fun messReductionSSO(
        @RequestParam(value = "ticket", required = false) ticket: String?,
        @RequestParam(value = "token", required = false) queryToken: String?,
        request: HttpServletRequest,
        response: HttpServletResponse
    ) {
        val userId = resolveAuthenticatedUserId(ticket, queryToken, request)
        if (userId == null) {
            log.warn("Unauthorized Mess Reduction SSO attempt (missing, invalid, or revoked credentials)")
            response.sendRedirect("$messReductionUrl/staff-login?error=unauthorized")
            return
        }

        val user = userRepository.findById(userId).orElse(null)
        if (user == null || !user.isEnabled) {
            log.warn("Mess Reduction SSO rejected for missing or disabled user: {}", userId)
            response.sendRedirect("$messReductionUrl/staff-login?error=unauthorized")
            return
        }

        val liveRole = user.role?.trim()?.uppercase() ?: "NONE"
        if (user is StudentEntity || liveRole !in staffSsoRoles) {
            handleStudentSso(user.id, response)
            return
        }

        val authResult = messReductionSSOService.authenticateStaff()
        if (!authResult.success || authResult.token.isNullOrBlank()) {
            log.error("Mess Reduction SSO authentication failed: {}", authResult.errorMessage)
            response.sendRedirect("$messReductionUrl/staff-login?error=sso_failed")
            return
        }

        // Set cookies on parent domain so messreduction.gces.net.in receives and can read them
        val maxAgeSeconds = 7 * 24 * 60 * 60 // 7 days
        val staffToken = authResult.token
        val staffUsername = authResult.username ?: "office"
        val staffRole = authResult.role ?: "Office"

        addDomainCookie(response, "staffToken", staffToken, maxAgeSeconds)
        addDomainCookie(response, "staffUsername", staffUsername, maxAgeSeconds)
        addDomainCookie(response, "staffRole", staffRole, maxAgeSeconds)
        addDomainCookie(response, "auth_token", staffToken, maxAgeSeconds)
        addDomainCookie(response, "staff_role", staffRole, maxAgeSeconds)
        addDomainCookie(response, "user_type", "STAFF", maxAgeSeconds)

        // Redirect directly to the office dashboard
        val targetPath = if (staffRole.equals("Office", ignoreCase = true)) "/office" else "/staff-login"
        response.sendRedirect("$messReductionUrl$targetPath")
    }

    private fun resolveAuthenticatedUserId(
        ticket: String?,
        queryToken: String?,
        request: HttpServletRequest
    ): String? {
        if (!ticket.isNullOrBlank()) {
            return ssoTicketService.consumeTicket(ticket)
        }
        val token = request.getHeader("Authorization")?.takeIf { it.startsWith("Bearer ") }?.substring(7)
            ?: queryToken
        if (token.isNullOrBlank() || !jwtUtils.validateToken(token) || jwtUtils.isTempToken(token)) {
            return null
        }
        val sessionId = jwtUtils.getSessionIdFromToken(token)
        if (sessionId != null) {
            val isActive = sessionRepository.findById(sessionId).map { it.isActive }.orElse(false)
            if (!isActive) return null
        }
        return jwtUtils.getUserIdFromToken(token)
    }

    private fun handleStudentSso(userId: String, response: HttpServletResponse) {
        val baseUrl = messReductionUrl.trim().trimEnd('/')
        val regno = userId.trim()
        if (regno.isBlank()) {
            log.warn("Student Mess Reduction SSO attempt with blank register number")
            response.sendRedirect("$baseUrl/student-login?error=unauthorized")
            return
        }

        if (!messReductionSSOService.isStudentSsoConfigured) {
            log.error("Mess Reduction Student SSO request rejected: MESSREDUCTION_SSO_SECRET is not configured")
            response.sendRedirect("$baseUrl/student-login?error=sso_not_configured")
            return
        }

        val params = messReductionSSOService.buildStudentSsoParams(regno)
        response.status = HttpServletResponse.SC_OK
        response.setHeader("Cache-Control", "no-store")
        response.setHeader("Referrer-Policy", "no-referrer")
        response.contentType = "text/html;charset=UTF-8"
        response.writer.write(renderStudentSsoForm(baseUrl, params))
    }

    private fun renderStudentSsoForm(portalUrl: String, params: MessReductionStudentSsoParams): String {
        val action = HtmlUtils.htmlEscape("$portalUrl/api/auth/hostel-sso")
        val ts = HtmlUtils.htmlEscape(params.ts)
        val nonce = HtmlUtils.htmlEscape(params.nonce)
        val regno = HtmlUtils.htmlEscape(params.regno)
        val sig = HtmlUtils.htmlEscape(params.sig)

        return """
            <!doctype html>
            <html><head><meta charset="utf-8"><title>Opening Mess Reduction Portal…</title></head>
            <body>
              <form id="sso" method="POST" action="$action">
                <input type="hidden" name="ts" value="$ts">
                <input type="hidden" name="nonce" value="$nonce">
                <input type="hidden" name="regno" value="$regno">
                <input type="hidden" name="sig" value="$sig">
                <noscript><button type="submit">Continue to Mess Reduction Portal</button></noscript>
              </form>
              <script>document.getElementById("sso").submit();</script>
            </body></html>
        """.trimIndent()
    }

    private fun addDomainCookie(
        response: HttpServletResponse,
        name: String,
        value: String,
        maxAge: Int
    ) {
        val encodedValue = URLEncoder.encode(value, StandardCharsets.UTF_8)
        val domainAttr = if (cookieDomain.isNotBlank()) "; Domain=$cookieDomain" else ""
        // Note: Do NOT mark HttpOnly because messreduction's frontend React app reads document.cookie via xl()
        val cookieHeader = "$name=$encodedValue; Path=/; Max-Age=$maxAge$domainAttr; Secure; SameSite=Lax"
        response.addHeader("Set-Cookie", cookieHeader)
    }
}
