package com.barath.gceshostelserver.security

import io.github.bucket4j.ConsumptionProbe
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import org.springframework.web.servlet.HandlerInterceptor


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
        if ("OPTIONS".equals(request.method, ignoreCase = true)) {
            return true
        }

        val clientIp = extractClientIp(request)
        val requestUri = request.requestURI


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


        val endpointType = determineEndpointType(requestUri, request.method)


        val tokenBucket = securityService.resolveBucket(clientIp, endpointType)
        val probe: ConsumptionProbe = tokenBucket.tryConsumeAndReturnRemaining(1)

        if (probe.isConsumed) {

            response.addHeader("X-Rate-Limit-Remaining", probe.remainingTokens.toString())
            return true
        } else {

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


    private fun extractClientIp(request: HttpServletRequest): String {
        val remoteAddr = request.remoteAddr ?: "unknown"
        if (isTrustedProxy(remoteAddr)) {
            val xForwardedFor = request.getHeader("X-Forwarded-For")
            if (!xForwardedFor.isNullOrBlank()) {
                return xForwardedFor.split(",").first().trim()
            }
            val xRealIp = request.getHeader("X-Real-IP")
            if (!xRealIp.isNullOrBlank()) {
                return xRealIp.trim()
            }
        }
        return remoteAddr
    }

    private fun isTrustedProxy(remoteAddr: String): Boolean {
        return try {
            val addr = java.net.InetAddress.getByName(remoteAddr)
            addr.isLoopbackAddress || addr.isSiteLocalAddress || addr.isLinkLocalAddress
        } catch (_: Exception) {
            false
        }
    }


    private fun determineEndpointType(requestUri: String, method: String): EndpointType {
        // Authentication endpoints always take priority regardless of HTTP method
        when {
            requestUri.contains("/api/login", ignoreCase = true) -> return EndpointType.LOGIN
            requestUri.contains("/api/auth/refresh", ignoreCase = true) -> return EndpointType.REFRESH
            requestUri.contains("/api/auth/forgot-password", ignoreCase = true) ||
            requestUri.contains("/api/auth/reset-password", ignoreCase = true) -> return EndpointType.FORGOT_PASSWORD
        }

        // Non-idempotent methods — classify as WRITE or BULK
        if (method.uppercase() in listOf("POST", "PUT", "PATCH", "DELETE")) {
            // Bulk/batch/cascade operations get the strictest limit
            if (requestUri.contains("bulk", ignoreCase = true) ||
                requestUri.contains("bundle", ignoreCase = true) ||
                requestUri.contains("cascade", ignoreCase = true)
            ) return EndpointType.BULK

            return EndpointType.WRITE
        }

        // Read-only (GET, HEAD, OPTIONS)
        return when {
            requestUri.startsWith("/api/admin", ignoreCase = true) -> EndpointType.ADMIN
            else -> EndpointType.STUDENT
        }
    }
}
