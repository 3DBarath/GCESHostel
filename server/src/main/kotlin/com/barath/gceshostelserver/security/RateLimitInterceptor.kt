package com.barath.gceshostelserver.security

import io.github.bucket4j.ConsumptionProbe
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import org.springframework.web.servlet.HandlerInterceptor

/**
 * HTTP Interceptor that enforces rate limits before controller execution.
 * 
 * Execution flow:
 * 1. Extract client IP
 * 2. Check blacklist → return 403 if banned (Layer 1 - O(1))
 * 3. Determine endpoint type
 * 4. Check rate limit → return 429 if exceeded (Layer 2)
 * 5. Record violation if limit exceeded
 * 6. Add rate limit headers to response
 */
@Component
class RateLimitInterceptor(
    private val securityService: SecurityService
) : HandlerInterceptor {
    
    private val logger = LoggerFactory.getLogger(RateLimitInterceptor::class.java)
    
    override fun preHandle(
        request: HttpServletRequest,
        response: HttpServletResponse,
        handler: Any
    ): Boolean {
        val clientIp = extractClientIp(request)
        val requestUri = request.requestURI
        
        // Layer 1: Blacklist check (fastest - O(1))
        if (securityService.isIpBlocked(clientIp)) {
            val remainingSeconds = securityService.getBanRemainingSeconds(clientIp)
            logger.warn("Blocked request from banned IP: $clientIp to $requestUri. Remaining: ${remainingSeconds}s")
            
            response.addHeader("Retry-After", remainingSeconds.toString())
            response.addHeader("X-Rate-Limit-Retry-After-Seconds", remainingSeconds.toString())
            
            response.status = 429
            response.contentType = "application/json"
            response.characterEncoding = "UTF-8"
            response.writer.write(
                """
                {
                    "success": false,
                    "message": "You are temporarily banned. Please try again in ${formatDuration(remainingSeconds)}.",
                    "code": "RATE_LIMIT_EXCEEDED"
                }
                """.trimIndent()
            )
            return false
        }
        
        // Determine endpoint type based on request path
        val endpointType = determineEndpointType(requestUri)
        
        // Layer 2: Rate limit check
        val tokenBucket = securityService.resolveBucket(clientIp, endpointType)
        val probe: ConsumptionProbe = tokenBucket.tryConsumeAndReturnRemaining(1)
        
        if (probe.isConsumed) {
            // Request allowed - add informational headers
            response.addHeader("X-Rate-Limit-Remaining", probe.remainingTokens.toString())
            return true
        } else {
            // Rate limit exceeded
            securityService.recordViolation(clientIp, endpointType)
            
            val waitForRefill = probe.nanosToWaitForRefill / 1_000_000_000
            response.addHeader("Retry-After", waitForRefill.toString())
            response.addHeader("X-Rate-Limit-Retry-After-Seconds", waitForRefill.toString())
            
            logger.warn("Rate limit exceeded for IP: $clientIp on ${endpointType.name} endpoint ($requestUri)")
            response.status = HttpStatus.TOO_MANY_REQUESTS.value()
            response.contentType = "application/json"
            response.characterEncoding = "UTF-8"
            response.writer.write(
                """
                {
                    "success": false,
                    "message": "Rate limit exceeded. Please retry after ${waitForRefill}s.",
                    "code": "RATE_LIMIT_EXCEEDED"
                }
                """.trimIndent()
            )
            return false
        }
    }

    private fun formatDuration(seconds: Long): String {
        return when {
            seconds < 60 -> "$seconds seconds"
            seconds < 3600 -> "${seconds / 60} minutes"
            else -> "${seconds / 3600} hours"
        }
    }
    
    /**
     * Extract client IP address, handling proxies and load balancers
     */
    private fun extractClientIp(request: HttpServletRequest): String {
        // Check common proxy headers
        val xForwardedFor = request.getHeader("X-Forwarded-For")
        if (!xForwardedFor.isNullOrBlank()) {
            // Take the first IP in the chain (original client)
            return xForwardedFor.split(",").first().trim()
        }
        
        val xRealIp = request.getHeader("X-Real-IP")
        if (!xRealIp.isNullOrBlank()) {
            return xRealIp.trim()
        }
        
        // Fallback to direct remote address
        return request.remoteAddr ?: "unknown"
    }
    
    /**
     * Determine endpoint type based on request URI
     * This determines which rate limit tier to apply
     */
    private fun determineEndpointType(requestUri: String): EndpointType {
        return when {
            // Login endpoints - strictest limits
            requestUri.contains("/api/login", ignoreCase = true) -> EndpointType.LOGIN
            
            // Admin endpoints - moderate limits
            requestUri.startsWith("/api/admin", ignoreCase = true) -> EndpointType.ADMIN
            
            // All other student/public endpoints - lenient limits
            else -> EndpointType.STUDENT
        }
    }
}
