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


    private val secretKey: Key = Keys.hmacShaKeyFor(secretKeyString.toByteArray(StandardCharsets.UTF_8))

    private val jwtExpirationMs = 1000L * 60 * 60 * 24 * 30 // 30 days

    private val tempTokenExpirationMs = 30 * 60 * 1000L

    fun generateToken(userId: String, role: String, sessionId: String? = null): String {
        val now = System.currentTimeMillis()

        return Jwts.builder()
            .setSubject(userId)
            .claim("role", role)
            .apply {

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

    fun getRoleFromToken(token: String?): String {
        if (token == null) return "STUDENT"
        return try {
            val claims = Jwts.parserBuilder()
                .setSigningKey(secretKey)
                .build()
                .parseClaimsJws(token)
                .body


            (claims["role"] as? String) ?: "STUDENT"
        } catch (e: Exception) {

            "STUDENT"
        }
    }

    fun getSessionIdFromToken(token: String?): String? {
        if (token == null) return null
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

    fun isTempToken(token: String?): Boolean {
        if (token == null) return false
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

    fun validateToken(token: String?): Boolean {
        if (token == null) return false
        try {
            Jwts.parserBuilder()
                .setSigningKey(secretKey)
                .build()
                .parseClaimsJws(token)
            return true
        } catch (e: Exception) {

            return false
        }
    }


    @Throws(Exception::class)
    fun validateTokenAndThrow(token: String) {
        Jwts.parserBuilder()
            .setSigningKey(secretKey)
            .build()
            .parseClaimsJws(token)
    }
}
