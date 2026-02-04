package com.barath.gceshostelserver.security

import io.jsonwebtoken.Jwts
import io.jsonwebtoken.SignatureAlgorithm
import io.jsonwebtoken.security.Keys
import org.springframework.stereotype.Component
import java.nio.charset.StandardCharsets
import java.security.Key
import java.util.*

@Component
class JwtUtils {

    // In production, this should be in application.properties/env variables
    // Using a sufficiently long secret key for HS256 (minimum 256 bits / 32 bytes)
    private val secretKeyString = "REDACTED_JWT_SECRET"
    private val secretKey: Key = Keys.hmacShaKeyFor(secretKeyString.toByteArray(StandardCharsets.UTF_8))

    // Token validity: 15 days (as per requirements)
    private val jwtExpirationMs = 15 * 24 * 60 * 60 * 1000L

    fun generateToken(userId: String, role: String): String {
        return Jwts.builder()
            .setSubject(userId)
            .claim("role", role)
            .setIssuedAt(Date())
            .setExpiration(Date(System.currentTimeMillis() + jwtExpirationMs))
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
        return Jwts.parserBuilder()
            .setSigningKey(secretKey)
            .build()
            .parseClaimsJws(token)
            .body["role"] as String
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
}
