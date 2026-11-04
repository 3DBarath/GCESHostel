package com.barath.gceshostelserver.controller

import com.barath.gceshostelserver.security.JwtUtils
import com.barath.gceshostelserver.service.MessReductionSSOService
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

@Controller
@RequestMapping("/api/auth")
class MessReductionSSOController(
    private val jwtUtils: JwtUtils,
    private val messReductionSSOService: MessReductionSSOService,
    @Value("\${app.messreduction.url:https://messreduction.gces.net.in}")
    private val messReductionUrl: String,
    @Value("\${app.messreduction.cookie-domain:.gces.net.in}")
    private val cookieDomain: String
) {
    private val log = LoggerFactory.getLogger(MessReductionSSOController::class.java)

    @GetMapping("/messreduction-sso")
    fun messReductionSSO(
        @RequestParam(value = "token", required = false) queryToken: String?,
        request: HttpServletRequest,
        response: HttpServletResponse
    ) {
        val token = queryToken
            ?: request.getHeader("Authorization")?.takeIf { it.startsWith("Bearer ") }?.substring(7)

        if (token.isNullOrBlank() || !jwtUtils.validateToken(token)) {
            log.warn("Unauthorized Mess Reduction SSO attempt (missing or invalid token)")
            response.sendRedirect("$messReductionUrl/staff-login?error=unauthorized")
            return
        }

        val role = jwtUtils.getRoleFromToken(token)
        if (role.equals("STUDENT", ignoreCase = true)) {
            log.warn("Student user attempted staff SSO")
            response.sendRedirect("$messReductionUrl/staff-login?error=forbidden")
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
