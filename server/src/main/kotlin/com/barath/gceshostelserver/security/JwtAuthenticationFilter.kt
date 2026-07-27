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

    private val log = LoggerFactory.getLogger(this::class.java)

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {
        try {

            if ("OPTIONS".equals(request.method, ignoreCase = true)) {
                filterChain.doFilter(request, response)
                return
            }

            val path = request.requestURI
            if (path.contains("/api/auth/refresh") || 
                path.contains("/api/login") || 
                path.contains("/api/register") ||
                path.contains("/api/auth/verify-details")) {
                filterChain.doFilter(request, response)
                return
            }


            val jwt = parseJwt(request)


            if (jwt == null) {
                filterChain.doFilter(request, response)
                return
            }

            try {

                jwtUtils.validateTokenAndThrow(jwt)

                val userId = jwtUtils.getUserIdFromToken(jwt)
                val role = jwtUtils.getRoleFromToken(jwt)
                val sessionId = jwtUtils.getSessionIdFromToken(jwt)


                if (jwtUtils.isTempToken(jwt)) {

                    val authorities = listOf(SimpleGrantedAuthority("TEMP"))
                    val authentication = UsernamePasswordAuthenticationToken(userId, null, authorities)
                    SecurityContextHolder.getContext().authentication = authentication
                } else if (sessionId != null) {

                    val session = sessionRepository.findById(sessionId)

                    if (session.isEmpty || !session.get().isActive) {

                        sendErrorResponse(
                            response,
                            HttpServletResponse.SC_UNAUTHORIZED,
                            "SESSION_REVOKED",
                            "Your session has been revoked"
                        )
                        return
                    }


                    val authorities = listOf(SimpleGrantedAuthority(role))
                    val authentication = UsernamePasswordAuthenticationToken(userId, null, authorities)
                    SecurityContextHolder.getContext().authentication = authentication
                } else {


                    log.warn("Token without sessionId detected for user: $userId. This should be refreshed.")

                    val authorities = listOf(SimpleGrantedAuthority(role))
                    val authentication = UsernamePasswordAuthenticationToken(userId, null, authorities)
                    SecurityContextHolder.getContext().authentication = authentication
                }
            } catch (e: ExpiredJwtException) {


                log.debug("Token expired for user. Client should refresh token.")
                sendErrorResponse(
                    response,
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "TOKEN_EXPIRED",
                    "Access token has expired. Please refresh."
                )
                return
            } catch (e: JwtException) {
                log.error("Invalid JWT token: ${e.message}")
                sendErrorResponse(
                    response,
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "INVALID_TOKEN",
                    "Invalid token"
                )
                return
            }
        } catch (e: Exception) {
            log.error("Cannot set user authentication: {}", e)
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
