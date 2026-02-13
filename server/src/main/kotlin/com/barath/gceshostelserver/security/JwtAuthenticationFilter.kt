package com.barath.gceshostelserver.security

import com.barath.gceshostelserver.repository.SessionRepository
import io.jsonwebtoken.ExpiredJwtException
import io.jsonwebtoken.JwtException
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter

@Component
class JwtAuthenticationFilter(
    private val jwtUtils: JwtUtils,
    private val sessionRepository: SessionRepository
) : OncePerRequestFilter() {

    private val logger = LoggerFactory.getLogger(this::class.java)

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {
        try {
            // Skip JWT validation for refresh endpoint (it's public and handles expired access tokens)
            if (request.requestURI.contains("/api/auth/refresh")) {
                filterChain.doFilter(request, response)
                return
            }

            val jwt = parseJwt(request)

            // No JWT provided - continue without authentication
            if (jwt == null) {
                filterChain.doFilter(request, response)
                return
            }

            try {
                // Validate token and throw ExpiredJwtException if expired
                jwtUtils.validateTokenAndThrow(jwt)

                val userId = jwtUtils.getUserIdFromToken(jwt)
                val role = jwtUtils.getRoleFromToken(jwt)
                val sessionId = jwtUtils.getSessionIdFromToken(jwt)

                // Skip session check for temp tokens (onboarding)
                if (jwtUtils.isTempToken(jwt)) {
                    // Allow temp tokens to pass through without session validation
                    val authorities = listOf(SimpleGrantedAuthority("TEMP"))
                    val authentication = UsernamePasswordAuthenticationToken(userId, null, authorities)
                    SecurityContextHolder.getContext().authentication = authentication
                } else if (sessionId != null) {
                    // Validate session is active in database
                    val session = sessionRepository.findById(sessionId)

                    if (session.isEmpty || !session.get().isActive) {
                        // Session has been revoked - send custom error
                        sendErrorResponse(
                            response,
                            HttpServletResponse.SC_UNAUTHORIZED,
                            "SESSION_REVOKED",
                            "Your session has been revoked"
                        )
                        return
                    }

                    // Session is valid - proceed with authentication
                    val authorities = listOf(SimpleGrantedAuthority(role))
                    val authentication = UsernamePasswordAuthenticationToken(userId, null, authorities)
                    SecurityContextHolder.getContext().authentication = authentication
                } else {
                    // ⚠️ NEW: Token without sessionId - instead of rejecting, log a warning
                    // This can happen with old tokens or during migration
                    logger.warn("Token without sessionId detected for user: $userId. This should be refreshed.")
                    // Allow request to proceed; client will handle if needed
                    val authorities = listOf(SimpleGrantedAuthority(role))
                    val authentication = UsernamePasswordAuthenticationToken(userId, null, authorities)
                    SecurityContextHolder.getContext().authentication = authentication
                }
            } catch (e: ExpiredJwtException) {
                // ⚠️ CRITICAL FIX: Send a SPECIFIC code for expired tokens
                // Client's AuthInterceptor will recognize this and trigger refresh
                logger.debug("Token expired for user. Client should refresh token.")
                sendErrorResponse(
                    response,
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "TOKEN_EXPIRED",
                    "Access token has expired. Please refresh."
                )
                return
            } catch (e: JwtException) {
                logger.error("Invalid JWT token: ${e.message}")
                sendErrorResponse(
                    response,
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "INVALID_TOKEN",
                    "Invalid token"
                )
                return
            }
        } catch (e: Exception) {
            logger.error("Cannot set user authentication: {}", e)
        }

        filterChain.doFilter(request, response)
    }

    private fun sendErrorResponse(response: HttpServletResponse, status: Int, code: String, message: String) {
        response.status = status
        response.contentType = "application/json"
        response.writer.write("""{"code":"$code","message":"$message"}""")
    }

    private fun parseJwt(request: HttpServletRequest): String? {
        val headerAuth = request.getHeader("Authorization")
        if (headerAuth != null && headerAuth.startsWith("Bearer ")) {
            return headerAuth.substring(7)
        }
        return null
    }
}
