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
    private val sessionRepository: com.barath.gceshostelserver.repository.SessionRepository,
    private val authService: com.barath.gceshostelserver.service.AuthService,
    private val systemSettingsRepository: com.barath.gceshostelserver.repository.SystemSettingsRepository
) {


    @GetMapping("/system/status")
    fun getSystemStatus(): ResponseEntity<com.barath.common.dto.SystemStatusResponse> {
        val settings = systemSettingsRepository.findById("GLOBAL").orElse(
            com.barath.gceshostelserver.data.entity.SystemSettingsEntity()
        )
        return ResponseEntity.ok()
            .cacheControl(org.springframework.http.CacheControl.maxAge(5, java.util.concurrent.TimeUnit.MINUTES))
            .body(
                com.barath.common.dto.SystemStatusResponse(
                    isAppLocked = settings.isAppLocked,
                    lockMessage = settings.appLockMessage
                )
            )
    }

    @PostMapping("/refresh")
    @Transactional
    fun refreshToken(@RequestBody request: RefreshTokenRequest): ResponseEntity<AuthResponse> {
        try {

            val refreshTokenEntity = refreshTokenRepository.findByToken(request.refreshToken)
                ?: return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                    AuthResponse(success = false, message = "Invalid refresh token")
                )


            if (refreshTokenEntity.expiresAt.isBefore(LocalDateTime.now())) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                    AuthResponse(success = false, message = "Refresh token expired")
                )
            }


            if (refreshTokenEntity.isRevoked) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                    AuthResponse(success = false, message = "Refresh token has been revoked")
                )
            }


            val userId = refreshTokenEntity.userId


            val user = userRepository.findById(userId).orElse(null)
            val role = user.role ?: "STUDENT"


            val activeSessions = sessionRepository.findByUserIdAndIsActive(userId, true)
            if (activeSessions.isEmpty()) {

                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                    AuthResponse(success = false, message = "Session expired or revoked")
                )
            }

            val activeSession = activeSessions.first()


            refreshTokenRepository.revokeToken(request.refreshToken)


            val newAccessToken = jwtUtils.generateToken(userId, role, activeSession.sessionId)
            val newRefreshToken = UUID.randomUUID().toString()

            activeSession.accessToken = newAccessToken
            sessionRepository.save(activeSession)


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


            refreshTokenRepository.deleteByUserId(userId)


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

    @PostMapping("/forgot-password")
    fun forgotPassword(@RequestBody request: com.barath.gceshostelserver.dto.ForgotPasswordRequest): ResponseEntity<AuthResponse> {
        return try {
            authService.forgotPassword(request.email, request.platform)
            ResponseEntity.ok(AuthResponse(success = true, message = "Password reset link sent to your email"))
        } catch (e: Exception) {
            ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                AuthResponse(success = false, message = e.message ?: "Error sending reset link")
            )
        }
    }

    @PostMapping("/reset-password")
    fun resetPassword(@RequestBody request: com.barath.gceshostelserver.dto.ResetPasswordRequest): ResponseEntity<AuthResponse> {
        return try {
            authService.resetPassword(request.token, request.newPassword)
            ResponseEntity.ok(AuthResponse(success = true, message = "Password reset successfully"))
        } catch (e: Exception) {
            ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                AuthResponse(success = false, message = e.message ?: "Error resetting password")
            )
        }
    }
}
