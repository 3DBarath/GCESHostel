package com.barath.gceshostelserver.security

import io.jsonwebtoken.Jwts
import io.jsonwebtoken.SignatureAlgorithm
import io.jsonwebtoken.security.Keys
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.nio.charset.StandardCharsets
import java.security.Key
import java.util.*

@Component
class JwtUtils(
    @Value("\${jwt.secret}")
    private val secretKeyString: String
) {

    // In production, this should be in application.properties/env variables
    // Using a sufficiently long secret key for HS256 (minimum 256 bits / 32 bytes)
//    private val secretKeyString = "REDACTED_JWT_SECRET"
    private val secretKey: Key = Keys.hmacShaKeyFor(secretKeyString.toByteArray(StandardCharsets.UTF_8))

    // Token validity: 15 minutes (reduced from 15 days for security)
    private val jwtExpirationMs = 15 * 60 * 1000L // 15 minutes

    // Temporary token for onboarding (30 minutes)
    private val tempTokenExpirationMs = 30 * 60 * 1000L

    fun generateToken(userId: String, role: String, sessionId: String? = null): String {
        val now = System.currentTimeMillis()

        return Jwts.builder()
            .setSubject(userId)
            .claim("role", role)
            .apply {
                // Only add sessionId if it's not null
                sessionId?.let { claim("sessionId", it) }
            }
            .setIssuedAt(Date(now))
            .setExpiration(Date(now + jwtExpirationMs))
            .signWith(secretKey, SignatureAlgorithm.HS256)
            .compact()
    }

    fun generateTempToken(userId: String): String {
        return Jwts.builder()
            .setSubject(userId)
            .claim("temp", true)
            .setIssuedAt(Date())
            .setExpiration(Date(System.currentTimeMillis() + tempTokenExpirationMs))
            .signWith(secretKey, SignatureAlgorithm.HS256)
            .compact()
    }

    fun getUserIdFromToken(token: String): String {
        return Jwts.parserBuilder()
            .setSigningKey(secretKey)
            .build()
            .parseClaimsJws(token)
            .body
            .subject
    }

    fun getRoleFromToken(token: String): String {
        return try {
            val claims = Jwts.parserBuilder()
                .setSigningKey(secretKey)
                .build()
                .parseClaimsJws(token)
                .body

            // Use safe casting and provide a fallback
            (claims["role"] as? String) ?: "STUDENT"
        } catch (e: Exception) {
            // Log the error if necessary and return a safe default
            "STUDENT"
        }
    }

    fun getSessionIdFromToken(token: String): String? {
        return try {
            Jwts.parserBuilder()
                .setSigningKey(secretKey)
                .build()
                .parseClaimsJws(token)
                .body["sessionId"] as? String
        } catch (e: Exception) {
            null
        }
    }

    fun isTempToken(token: String): Boolean {
        return try {
            Jwts.parserBuilder()
                .setSigningKey(secretKey)
                .build()
                .parseClaimsJws(token)
                .body["temp"] as? Boolean ?: false
        } catch (e: Exception) {
            false
        }
    }

    fun validateToken(token: String): Boolean {
        try {
            Jwts.parserBuilder()
                .setSigningKey(secretKey)
                .build()
                .parseClaimsJws(token)
            return true
        } catch (e: Exception) {
            // Log error if needed: e.g., expired, malformed, signature invalid
            return false
        }
    }

    /**
     * Validates token and throws exception if invalid.
     * Used by filter to distinguish between expired (401) and invalid (401/403)
     */
    @Throws(Exception::class)
    fun validateTokenAndThrow(token: String) {
        Jwts.parserBuilder()
            .setSigningKey(secretKey)
            .build()
            .parseClaimsJws(token)
    }
}
