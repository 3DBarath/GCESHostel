package com.barath.gceshostelserver.controller

import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.security.SsoRequestAuthenticator
import com.barath.gceshostelserver.service.AppSsoSigner
import com.barath.gceshostelserver.service.MessReductionSSOService
import com.barath.gceshostelserver.service.MessReductionStudentSsoParams
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.util.HtmlUtils

/**
 * Opens MessReduction for the signed-in GCESHostel user without a second login.
 *
 * Students: v1 signed student handoff to POST {MR}/api/auth/hostel-sso.
 * Staff:    v2 signed handoff (AppSsoSigner, audience MESS_REDUCTION) to
 *           POST {MR}/api/auth/hostel-staff-sso. MessReduction signs the
 *           person in as themselves with the responsibilities assigned to them
 *           in GCESOffice (staff_app_roles); there is no shared account.
 */
@Controller
@RequestMapping("/api/auth")
class MessReductionSSOController(
    private val ssoRequestAuthenticator: SsoRequestAuthenticator,
    private val messReductionSSOService: MessReductionSSOService,
    private val userRepository: UserRepository,
    @Value("\${app.messreduction.url:https://messreduction.gces.net.in}")
    private val messReductionUrl: String,
    @Value("\${app.messreduction.allow-query-token:true}")
    private val allowQueryToken: Boolean
) {
    private val log = LoggerFactory.getLogger(MessReductionSSOController::class.java)

    @GetMapping("/messreduction-sso")
    fun messReductionSSO(
        @RequestParam(value = "ticket", required = false) ticket: String?,
        @RequestParam(value = "token", required = false) queryToken: String?,
        request: HttpServletRequest,
        response: HttpServletResponse
    ) {
        // ?token= puts a session token in the link (it can reach proxy logs). Only Android builds from
        // before one-time tickets still send it. Each use is logged so the old link can be switched off
        // (MESSREDUCTION_ALLOW_QUERY_TOKEN=false) once the logs show nobody uses it any more.
        if (ticket.isNullOrBlank() && !queryToken.isNullOrBlank()) {
            log.warn("Mess Reduction sign-on through the old ?token= link ({}). Update the GCES Hostel app on that phone.",
                if (allowQueryToken) "accepted" else "refused: MESSREDUCTION_ALLOW_QUERY_TOKEN=false")
        }
        val userId = ssoRequestAuthenticator.resolveUserId(ticket, queryToken, request, allowQueryToken)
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

        if (user is StudentEntity) {
            handleStudentSso(user.id, response)
            return
        }

        handleStaffSso(user.id, response)
    }

    private fun handleStaffSso(userId: String, response: HttpServletResponse) {
        val baseUrl = messReductionUrl.trim().trimEnd('/')
        if (!messReductionSSOService.isStudentSsoConfigured) {
            log.error("Mess Reduction staff SSO rejected: MESSREDUCTION_SSO_SECRET is not configured")
            response.sendRedirect("$baseUrl/staff-login?error=sso_not_configured")
            return
        }
        val params = messReductionSSOService.buildStaffSsoParams(userId)
        writeHtml(response, AppSsoSigner.renderForm("$baseUrl/api/auth/hostel-staff-sso", "Mess Reduction Portal", params))
    }

    private fun writeHtml(response: HttpServletResponse, html: String) {
        response.status = HttpServletResponse.SC_OK
        response.setHeader("Cache-Control", "no-store")
        response.setHeader("Referrer-Policy", "no-referrer")
        response.contentType = "text/html;charset=UTF-8"
        response.writer.write(html)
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
}
