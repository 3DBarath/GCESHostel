package com.barath.gceshostelserver.controller

import com.barath.gceshostelserver.repository.SessionRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.security.JwtUtils
import com.barath.gceshostelserver.service.HostelSsoParams
import com.barath.gceshostelserver.service.NoDuePortalSSOService
import com.barath.gceshostelserver.service.SsoTicketService
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseBody
import org.springframework.web.util.HtmlUtils

@Controller
class NoDuePortalSSOController(
    private val jwtUtils: JwtUtils,
    private val noDuePortalSSOService: NoDuePortalSSOService,
    private val ssoTicketService: SsoTicketService,
    private val userRepository: UserRepository,
    private val sessionRepository: SessionRepository
) {
    private val log = LoggerFactory.getLogger(NoDuePortalSSOController::class.java)

    @GetMapping("/nodue-portal", "/api/auth/nodue-portal-sso")
    fun openNoDuePortal(
        @RequestParam(value = "ticket", required = false) ticket: String?,
        @RequestParam(value = "token", required = false) queryToken: String?,
        request: HttpServletRequest,
        response: HttpServletResponse
    ) {
        val userId = resolveAuthenticatedUserId(ticket, queryToken, request)
        if (userId == null) {
            log.warn("Unauthorized No Due Portal SSO attempt")
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Sign in to the Hostel Admin App first.")
            return
        }

        val user = userRepository.findById(userId).orElse(null)
        if (user == null || !user.isEnabled) {
            log.warn("No Due Portal SSO rejected for missing or disabled user: {}", userId)
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Sign in to the Hostel Admin App first.")
            return
        }

        val role = user.role
        if (!isHostelAdmin(role)) {
            log.warn("Forbidden No Due Portal SSO attempt for role {}", role)
            writeError(response, HttpServletResponse.SC_FORBIDDEN, "You do not have permission to open the No Due Portal.")
            return
        }

        if (!noDuePortalSSOService.isConfigured) {
            log.error("No Due Portal SSO request rejected: HOSTEL_SSO_SECRET is not configured")
            writeError(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE, "No Due Portal SSO is not configured.")
            return
        }

        val params = noDuePortalSSOService.buildHostelSsoParams(user.id)

        response.status = HttpServletResponse.SC_OK
        response.setHeader("Cache-Control", "no-store")
        response.setHeader("Referrer-Policy", "no-referrer")
        response.contentType = "text/html;charset=UTF-8"
        response.writer.write(renderForm(noDuePortalSSOService.portalUrl, params))
    }

    @GetMapping("/api/auth/nodue-portal-available")
    @ResponseBody
    fun availability(): Map<String, Boolean> =
        mapOf("available" to noDuePortalSSOService.isConfigured)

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

    private fun isHostelAdmin(role: String?): Boolean {
        val normalized = role?.trim()?.uppercase() ?: return false
        return normalized.startsWith("STAFF_") || normalized in setOf("HEAD", "HEAD_DEPT", "DEV_ADMIN")
    }

    private fun writeError(response: HttpServletResponse, status: Int, message: String) {
        response.status = status
        response.contentType = "text/plain;charset=UTF-8"
        response.writer.write(message)
    }

    private fun renderForm(portalUrl: String, params: HostelSsoParams): String {
        val action = HtmlUtils.htmlEscape("$portalUrl/sso/hostel/")
        val ts = HtmlUtils.htmlEscape(params.ts)
        val nonce = HtmlUtils.htmlEscape(params.nonce)
        val user = HtmlUtils.htmlEscape(params.user)
        val sig = HtmlUtils.htmlEscape(params.sig)

        return """
            <!doctype html>
            <html><head><meta charset="utf-8"><title>Opening No Due Portal…</title></head>
            <body>
              <form id="sso" method="POST" action="$action">
                <input type="hidden" name="ts" value="$ts">
                <input type="hidden" name="nonce" value="$nonce">
                <input type="hidden" name="user" value="$user">
                <input type="hidden" name="sig" value="$sig">
                <noscript><button type="submit">Continue to No Due Portal</button></noscript>
              </form>
              <script>document.getElementById("sso").submit();</script>
            </body></html>
        """.trimIndent()
    }
}
