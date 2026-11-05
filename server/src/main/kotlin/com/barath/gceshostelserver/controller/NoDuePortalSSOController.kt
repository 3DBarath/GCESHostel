package com.barath.gceshostelserver.controller

import com.barath.gceshostelserver.security.JwtUtils
import com.barath.gceshostelserver.service.HostelSsoParams
import com.barath.gceshostelserver.service.NoDuePortalSSOService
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
    private val noDuePortalSSOService: NoDuePortalSSOService
) {
    private val log = LoggerFactory.getLogger(NoDuePortalSSOController::class.java)

    @GetMapping("/nodue-portal", "/api/auth/nodue-portal-sso")
    fun openNoDuePortal(
        @RequestParam(value = "token", required = false) queryToken: String?,
        request: HttpServletRequest,
        response: HttpServletResponse
    ) {
        val token = queryToken
            ?: request.getHeader("Authorization")?.takeIf { it.startsWith("Bearer ") }?.substring(7)

        if (token.isNullOrBlank() || !jwtUtils.validateToken(token)) {
            log.warn("Unauthorized No Due Portal SSO attempt")
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Sign in to the Hostel Admin App first.")
            return
        }

        val role = jwtUtils.getRoleFromToken(token)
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

        val params = noDuePortalSSOService.buildHostelSsoParams(jwtUtils.getUserIdFromToken(token))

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
