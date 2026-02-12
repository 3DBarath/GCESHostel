package com.barath.gceshostelserver.security

import com.barath.gceshostelserver.repository.SessionRepository
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter

@Component
class


JwtAuthenticationFilter(
    private val jwtUtils: JwtUtils,
    private val sessionRepository: SessionRepository
) : OncePerRequestFilter() {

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
            if (jwt != null) {
                // This validates and throws ExpiredJwtException if expired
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
                    // Old token without sessionId - reject for security
                    logger.warn("Token without sessionId detected for user: $userId")
                }
            }
        } catch (e: io.jsonwebtoken.ExpiredJwtException) {
            // CRITICAL FIX: Send 401 for expired tokens so client trigger refresh
            sendErrorResponse(response, HttpServletResponse.SC_UNAUTHORIZED, "TOKEN_EXPIRED", "Token has expired")
            return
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
