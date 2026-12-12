package com.barath.gceshostelserver.security

import com.barath.gceshostelserver.repository.SessionRepository
import com.barath.gceshostelserver.service.SsoTicketService
import jakarta.servlet.http.HttpServletRequest
import org.springframework.stereotype.Component

/**
 * Resolves the GCESHostel user behind a browser SSO navigation request.
 *
 * Accepts, in order: a one-time ticket from POST /api/auth/sso-ticket, an
 * Authorization Bearer header, or (only where [allowQueryToken] is true, for
 * older clients) a JWT in the query string. JWTs must be non-temporary and
 * belong to an active session.
 */
@Component
class SsoRequestAuthenticator(
    private val jwtUtils: JwtUtils,
    private val ssoTicketService: SsoTicketService,
    private val sessionRepository: SessionRepository
) {
    fun resolveUserId(
        ticket: String?,
        queryToken: String?,
        request: HttpServletRequest,
        allowQueryToken: Boolean
    ): String? {
        if (!ticket.isNullOrBlank()) {
            return ssoTicketService.consumeTicket(ticket)
        }
        val token = request.getHeader("Authorization")?.takeIf { it.startsWith("Bearer ") }?.substring(7)
            ?: queryToken?.takeIf { allowQueryToken }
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
}
