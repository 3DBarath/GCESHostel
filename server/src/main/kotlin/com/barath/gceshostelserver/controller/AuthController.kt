package com.barath.gceshostelserver.controller

import com.barath.common.dto.AuthResponse
import com.barath.common.dto.RefreshTokenRequest
import com.barath.gceshostelserver.entity.RefreshTokenEntity
import com.barath.gceshostelserver.repository.RefreshTokenRepository
import com.barath.gceshostelserver.security.JwtUtils
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.*
import java.time.LocalDateTime
import java.util.*

@RestController
@RequestMapping("/api/auth")
class AuthController(
    private val jwtUtils: JwtUtils,
    private val refreshTokenRepository: RefreshTokenRepository,
    private val userRepository: com.barath.gceshostelserver.repository.UserRepository,
    private val sessionRepository: com.barath.gceshostelserver.repository.SessionRepository
) {

    /**
     * Refresh access token using refresh token
     * POST /api/auth/refresh
     */
    @PostMapping("/refresh")
    @Transactional
    fun refreshToken(@RequestBody request: RefreshTokenRequest): ResponseEntity<AuthResponse> {
        try {
            // Find refresh token
            val refreshTokenEntity = refreshTokenRepository.findByToken(request.refreshToken)
                ?: return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                    AuthResponse(success = false, message = "Invalid refresh token")
                )

            // Check if expired
            if (refreshTokenEntity.expiresAt.isBefore(LocalDateTime.now())) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                    AuthResponse(success = false, message = "Refresh token expired")
                )
            }

            // Check if revoked
            if (refreshTokenEntity.isRevoked) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                    AuthResponse(success = false, message = "Refresh token has been revoked")
                )
            }

            // Generate new access token
            val userId = refreshTokenEntity.userId

            // Get user role from DB
            val user = userRepository.findById(userId).orElse(null)
            val role = if (user is com.barath.gceshostelserver.data.entity.StudentEntity) {
                user.admin_level
            } else {
                "STUDENT" // Fallback or strict check
            }
            // Logic improvement: UserEntity might not be StudentEntity if we have Staff? 
            // Current codebase seems to treat all as StudentEntity or derived. 
            // But let's stay safe:
            // Actually `userRepository` in `AuthController` is `com.barath.gceshostelserver.repository.UserRepository`
            // which extends JpaRepository<UserEntity, String>.
            // But `UserEntity` has no `admin_level`. `StudentEntity` does.
            // We need to check if user is StudentEntity.

            // 1. Fetch active session to prevent "Token without sessionId" warning
            val activeSessions = sessionRepository.findByUserIdAndIsActive(userId, true)
            if (activeSessions.isEmpty()) {
                // If no active session exists, the user is effectively logged out
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                    AuthResponse(success = false, message = "Session expired or revoked")
                )
            }
            // Since we enforce single session, take the first one
            val activeSession = activeSessions.first()

            // Revoke old refresh token
            refreshTokenRepository.revokeToken(request.refreshToken)

            // Generate new tokens WITH sessionId
            val newAccessToken = jwtUtils.generateToken(userId, role, activeSession.sessionId)
            val newRefreshToken = UUID.randomUUID().toString()
            // Optional: Update session with new access token if needed for tracking
            activeSession.accessToken = newAccessToken
            sessionRepository.save(activeSession)

            // Save new refresh token
            val newRefreshEntity = RefreshTokenEntity(
                token = newRefreshToken,
                userId = userId,
                expiresAt = LocalDateTime.now().plusDays(7)
            )
            refreshTokenRepository.save(newRefreshEntity)

            return ResponseEntity.ok(
                AuthResponse(
                    success = true,
                    message = "Token refreshed successfully",
                    token = newAccessToken,
                    refreshToken = newRefreshToken
                )
            )

        } catch (e: Exception) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                AuthResponse(success = false, message = "Error refreshing token: ${e.message}")
            )
        }
    }

    /**
     * Logout - revoke all refresh tokens for user
     * POST /api/auth/logout
     */
    @PostMapping("/logout")
    @Transactional
    fun logout(@RequestHeader("Authorization") authHeader: String?): ResponseEntity<AuthResponse> {
        try {
            if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                    AuthResponse(success = false, message = "No token provided")
                )
            }

            val token = authHeader.substring(7)

            if (!jwtUtils.validateToken(token)) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                    AuthResponse(success = false, message = "Invalid token")
                )
            }

            val userId = jwtUtils.getUserIdFromToken(token)

            // Revoke all refresh tokens for this user
            refreshTokenRepository.deleteByUserId(userId)

            // Clear FCM Token to stop notifications
            val user = userRepository.findById(userId).orElse(null)
            if (user != null) {
                user.fcmToken = null
                userRepository.save(user)
            }

            return ResponseEntity.ok(
                AuthResponse(success = true, message = "Logged out successfully")
            )

        } catch (e: Exception) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                AuthResponse(success = false, message = "Error logging out: ${e.message}")
            )
        }
    }
}
