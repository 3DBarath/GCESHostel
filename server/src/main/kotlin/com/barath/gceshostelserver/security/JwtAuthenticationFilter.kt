package com.barath.gceshostelserver.security

import com.barath.gceshostelserver.repository.SessionRepository
import com.barath.gceshostelserver.repository.UserRepository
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
    private val sessionRepository: SessionRepository,
    private val userRepository: UserRepository
) : OncePerRequestFilter() {

    // Role hierarchy matching SecurityConfig.roleHierarchy: a role inherits everyone below it.
    // The filter grants the live role PLUS all inherited roles as authorities, so HEAD_DEPT
    // always carries NORMAL (and above), regardless of how stale the token's role claim is.
    private val roleHierarchy =
        org.springframework.security.access.hierarchicalroles.RoleHierarchyImpl.fromHierarchy(
            """
            DEV_ADMIN > HEAD
            HEAD > STAFF_ADMIN
            STAFF_ADMIN > HEAD_DEPT
            STAFF_WARDEN > HEAD_DEPT
            STAFF_MAINTENANCE > HEAD_DEPT
            STAFF_MESS > HEAD_DEPT
            HEAD_DEPT > NORMAL
            NORMAL > NONE
            """.trimIndent()
        )

    private val log = LoggerFactory.getLogger(this::class.java)

    // High-performance in-memory cache for live session and user role lookups (60s TTL)
    // Eliminates 2 redundant remote DB queries on 99% of requests.
    private val sessionValidationCache = com.github.benmanes.caffeine.cache.Caffeine.newBuilder()
        .maximumSize(5000)
        .expireAfterWrite(60, java.util.concurrent.TimeUnit.SECONDS)
        .build<String, Boolean>()

    private data class CachedUserAuth(val role: String, val isEnabled: Boolean)

    private val userAuthCache = com.github.benmanes.caffeine.cache.Caffeine.newBuilder()
        .maximumSize(2000)
        .expireAfterWrite(60, java.util.concurrent.TimeUnit.SECONDS)
        .build<String, CachedUserAuth>()

    // Throttle session last_activity updates to at most once every 30 minutes per session
    private val sessionActivityTouchCache = com.github.benmanes.caffeine.cache.Caffeine.newBuilder()
        .maximumSize(5000)
        .expireAfterWrite(30, java.util.concurrent.TimeUnit.MINUTES)
        .build<String, Boolean>()

    fun invalidateSessionCache(sessionId: String) {
        sessionValidationCache.invalidate(sessionId)
    }

    fun invalidateUserRoleCache(userId: String) {
        userAuthCache.invalidate(userId)
    }

    fun clearAuthCaches() {
        sessionValidationCache.invalidateAll()
        userAuthCache.invalidateAll()
    }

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
                path.contains("/api/auth/verify-details") ||
                path.contains("/api/auth/student-details") ||
                path.contains("/api/auth/messreduction-sso") ||
                path.contains("/api/auth/outpass-sso") ||
                path.contains("/api/auth/outpass-available") ||
                path.contains("/api/auth/nodue-portal-sso") ||
                path.contains("/api/auth/nodue-portal-available") ||
                path.contains("/nodue-portal") ||
                path.contains("/api/auth/forgot-password") ||
                path.contains("/api/auth/reset-password")) {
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
                    if (!path.startsWith("/api/auth/onboarding/")) {
                        sendErrorResponse(
                            response,
                            HttpServletResponse.SC_UNAUTHORIZED,
                            "TEMP_TOKEN_NOT_ALLOWED",
                            "Onboarding must be completed first"
                        )
                        return
                    }
                    val authorities = listOf(SimpleGrantedAuthority("TEMP"))
                    val authentication = UsernamePasswordAuthenticationToken(userId, null, authorities)
                    SecurityContextHolder.getContext().authentication = authentication
                } else {
                    if (sessionId != null) {
                        val isSessionActive = sessionValidationCache.get(sessionId) { id ->
                            sessionRepository.findById(id).map { it.isActive }.orElse(false)
                        } ?: false

                        if (!isSessionActive) {
                            sessionValidationCache.invalidate(sessionId)
                            sendErrorResponse(
                                response,
                                HttpServletResponse.SC_UNAUTHORIZED,
                                "SESSION_REVOKED",
                                "Your session has been revoked"
                            )
                            return
                        }

                        if (sessionActivityTouchCache.getIfPresent(sessionId) == null) {
                            sessionActivityTouchCache.put(sessionId, true)
                            sessionRepository.findById(sessionId).ifPresent { session ->
                                session.lastActivity = java.time.LocalDateTime.now()
                                sessionRepository.save(session)
                            }
                        }
                    } else {
                        log.warn("Token without sessionId detected for user: $userId. This should be refreshed.")
                    }

                    // Resolve live user & role from cache/database; never fall back to stale JWT role if deleted
                    val cachedAuth = userAuthCache.get(userId) { id ->
                        userRepository.findById(id)
                            .map { CachedUserAuth(it.role ?: "NONE", it.isEnabled) }
                            .orElse(CachedUserAuth("", false))
                    }

                    if (cachedAuth == null || cachedAuth.role.isEmpty()) {
                        userAuthCache.invalidate(userId)
                        sendErrorResponse(
                            response,
                            HttpServletResponse.SC_UNAUTHORIZED,
                            "USER_NOT_FOUND",
                            "User account no longer exists"
                        )
                        return
                    }

                    if (!cachedAuth.isEnabled) {
                        sendErrorResponse(
                            response,
                            HttpServletResponse.SC_UNAUTHORIZED,
                            "ACCOUNT_DISABLED",
                            "Your account has been disabled"
                        )
                        return
                    }

                    val authorities = reachableAuthorities(cachedAuth.role)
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

    // Expands a role through the hierarchy to include every inherited role
    // (e.g. HEAD_DEPT -> HEAD_DEPT + NORMAL), so inherited-role checks pass
    // even when the granted authority is just the single live role.
    private fun reachableAuthorities(rawRole: String): List<org.springframework.security.core.GrantedAuthority> {
        val authorities = roleHierarchy.getReachableGrantedAuthorities(
            listOf(SimpleGrantedAuthority(rawRole))
        )
        return authorities.toList()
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
