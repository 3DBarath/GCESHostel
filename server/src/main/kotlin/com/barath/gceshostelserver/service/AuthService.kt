package com.barath.gceshostelserver.service

import com.barath.common.dto.AuthResponse
import com.barath.common.dto.RefreshTokenRequest
import com.barath.common.dto.SystemStatusResponse
import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ResourceNotFoundException
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.data.entity.SessionEntity
import com.barath.gceshostelserver.data.entity.SystemSettingsEntity
import com.barath.gceshostelserver.data.mapper.toDomain
import com.barath.gceshostelserver.entity.RefreshTokenEntity
import com.barath.gceshostelserver.repository.RefreshTokenRepository
import com.barath.gceshostelserver.repository.SessionRepository
import com.barath.gceshostelserver.repository.SystemSettingsRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.security.JwtUtils
import com.barath.common.dto.VerifyStudentRequest
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.data.entity.StaffEntity
import com.barath.gceshostelserver.util.AfterCommitExecutor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.slf4j.LoggerFactory
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.*

@Service
class AuthService(
    private val userRepository: UserRepository,
    private val emailService: EmailService,
    private val passwordEncoder: PasswordEncoder,
    private val appStatsRepository: com.barath.gceshostelserver.repository.DailySystemStatsRepository,
    private val jwtUtils: JwtUtils,
    private val refreshTokenRepository: RefreshTokenRepository,
    private val sessionRepository: SessionRepository,
    private val systemSettingsRepository: SystemSettingsRepository,
    private val fcmService: FCMService,
    private val afterCommitExecutor: AfterCommitExecutor,
    private val applicationScope: CoroutineScope,
    private val jwtAuthenticationFilter: com.barath.gceshostelserver.security.JwtAuthenticationFilter
) {
    private val log = LoggerFactory.getLogger(AuthService::class.java)

    private val MAX_DAILY_EMAILS = 300

    /** Window during which a just-rotated refresh token is still accepted on replay. */
    private val REFRESH_GRACE_MINUTES = 2L

    @Transactional
    fun login(identifier: String, password: String, deviceId: String, fcmToken: String?): AuthResponse {
        val userEntity = try {
            userRepository.findByIdentifier(identifier)
        } catch (e: Exception) {
            log.error("Error fetching user for login (identifier: {}): {}", identifier, e.message, e)
            return AuthResponse(message = "Incorrect username")
        }

        if (userEntity != null) {
            log.debug("User found: {}, type: {}", userEntity.id, userEntity::class.simpleName)
            log.debug("User has password: {}", userEntity.password != null)

            if (userEntity.password != null && passwordEncoder.matches(password, userEntity.password)) {

                if (!userEntity.isEnabled) {
                    val reasonMsg = userEntity.disableReason?.takeIf { it.isNotBlank() }?.let { ": $it" } ?: ""
                    return AuthResponse(
                        success = false,
                        message = "Your account has been disabled$reasonMsg"
                    )
                }

                if (!userEntity.isProfileComplete) {
                    val tempToken = jwtUtils.generateTempToken(userEntity.id)
                    return AuthResponse(
                        success = false,
                        message = "ONBOARDING_REQUIRED",
                        token = tempToken,
                        user = null
                    )
                }

                sessionRepository.invalidateOtherDeviceSessions(userEntity.id, deviceId)

                val newSession = SessionEntity(
                    userId = userEntity.id,
                    deviceId = deviceId,
                    accessToken = "",
                    isActive = true
                )
                val savedSession = sessionRepository.save(newSession)
                val token = jwtUtils.generateToken(
                    userId = userEntity.id,
                    role = userEntity.role ?: "STUDENT",
                    sessionId = savedSession.sessionId
                )
                if (savedSession.sessionId == null) {
                    throw IllegalStateException("SessionId must not be null after session creation")
                }
                val refreshToken = UUID.randomUUID().toString()
                val refreshTokenEntity = RefreshTokenEntity(
                    token = refreshToken,
                    userId = userEntity.id,
                    expiresAt = LocalDateTime.now().plusDays(365)
                )
                refreshTokenRepository.save(refreshTokenEntity)

                savedSession.accessToken = token
                sessionRepository.save(savedSession)

                // Schedule async updates after transaction commits
                scheduleLoginAsyncUpdates(userEntity.id, userEntity.name, fcmToken)

                log.debug("About to call toDomain() on {}", userEntity::class.simpleName)
                val domainUser = userEntity.toDomain()

                return AuthResponse(
                    success = true,
                    user = domainUser,
                    token = token,
                    refreshToken = refreshToken
                )
            } else {
                return AuthResponse(message = "Incorrect Password")
            }
        } else {
            return AuthResponse(message = "Incorrect username")
        }
    }

    private fun scheduleLoginAsyncUpdates(userId: String, userName: String?, fcmToken: String?) {
        afterCommitExecutor.execute {
            applicationScope.launch {
                try {
                    // Update FCM token and last login in a separate new transaction
                    userRepository.findById(userId).ifPresent { user ->
                        if (!fcmToken.isNullOrBlank()) {
                            fcmService.releaseTokenFromOtherUsers(userId, fcmToken)
                            user.fcmToken = fcmToken
                        }
                        user.lastLogin = LocalDateTime.now()
                        userRepository.save(user)
                    }
                    // Welcome notification
                    fcmService.sendNotification(
                        targetUserId = userId,
                        title = "Welcome",
                        body = "Welcome back, ${userName ?: userId}!"
                    )
                } catch (e: Exception) {
                    log.warn("Async login update failed: {}", e.message)
                }
            }
        }
    }

    @Transactional(readOnly = true)
    fun getSystemStatus(): SystemStatusResponse {
        val settings = systemSettingsRepository.findById("GLOBAL")
            .orElse(SystemSettingsEntity())
        return SystemStatusResponse(
            isAppLocked = settings.isAppLocked,
            lockMessage = settings.appLockMessage
        )
    }

    @Transactional
    fun refreshToken(request: RefreshTokenRequest): AuthResponse {
        val token = request.refreshToken ?: return AuthResponse(success = false, message = "Invalid refresh token")
        val refreshTokenEntity = refreshTokenRepository.findByToken(token)
            ?: return AuthResponse(success = false, message = "Invalid refresh token")

        if (refreshTokenEntity.expiresAt.isBefore(LocalDateTime.now())) {
            return AuthResponse(success = false, message = "Refresh token expired")
        }

        if (refreshTokenEntity.isRevoked && !isWithinRevokeGrace(refreshTokenEntity)) {
            return AuthResponse(success = false, message = "Refresh token has been revoked")
        }

        val userId = refreshTokenEntity.userId
        val user = userRepository.findById(userId).orElse(null)
        if (user == null || !user.isEnabled) {
            return AuthResponse(success = false, message = "Account is disabled or no longer exists")
        }
        val role = user.role ?: "NONE"

        val activeSessions = sessionRepository.findByUserIdAndIsActive(userId, true)
        if (activeSessions.isEmpty()) {
            return AuthResponse(success = false, message = "Session expired or revoked")
        }

        val activeSession = activeSessions.first()
        refreshTokenRepository.revokeToken(token)

        val newAccessToken = jwtUtils.generateToken(userId, role, activeSession.sessionId)
        val newRefreshToken = UUID.randomUUID().toString()

        activeSession.accessToken = newAccessToken
        // ponytail: heartbeat for the 7-day idle cleanup; per-request touch if finer granularity matters
        activeSession.lastActivity = LocalDateTime.now()
        sessionRepository.save(activeSession)

        val newRefreshEntity = RefreshTokenEntity(
            token = newRefreshToken,
            userId = userId,
            expiresAt = LocalDateTime.now().plusDays(365)
        )
        refreshTokenRepository.save(newRefreshEntity)

        return AuthResponse(
            success = true,
            message = "Token refreshed successfully",
            token = newAccessToken,
            refreshToken = newRefreshToken
        )
    }

    /**
     * A revoked refresh token is still acceptable within a short grace window.
     * The server rotates tokens on every use, so a replayed token (lost response,
     * concurrent refresh, app killed mid-save) would otherwise get a hard 401 and
     * the client would log the user out. Tokens revoked outside the window, or
     * revoked with no timestamp (a hard revoke), are still rejected.
     */
    private fun isWithinRevokeGrace(entity: RefreshTokenEntity): Boolean {
        val revokedAt = entity.revokedAt ?: return false
        return revokedAt.isAfter(LocalDateTime.now().minusMinutes(REFRESH_GRACE_MINUTES))
    }

    @Transactional
    fun logout(userId: String) {
        refreshTokenRepository.deleteByUserId(userId)
        sessionRepository.invalidateAllUserSessions(userId)

        val user = userRepository.findById(userId).orElse(null)
        if (user != null) {
            user.fcmToken = null
            userRepository.save(user)
        }
    }

    @Transactional
    fun forgotPassword(email: String, platform: String = "WEB") {
        // 1. Check Rate Limit
        val today = LocalDate.now()
        val stats = appStatsRepository.findById(today).orElse(
            com.barath.gceshostelserver.entity.DailySystemStats(date = today, emailCount = 0)
        )

        if (stats.emailCount >= MAX_DAILY_EMAILS) {
            throw ValidationException("Daily email limit reached. Please try again tomorrow.")
        }

        val user = userRepository.findByEmail(email).orElseThrow {
            ResourceNotFoundException("User", email)
        }

        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789" // No 0/O/1/l/I to avoid confusion
        val secureRandom = java.security.SecureRandom()
        val token = (1..6).map { chars[secureRandom.nextInt(chars.length)] }.joinToString("")
        user.resetPasswordToken = token
        user.resetPasswordTokenExpiry = LocalDateTime.now().plusMinutes(20)
        userRepository.save(user)

        stats.emailCount += 1
        appStatsRepository.save(stats)

        val serviceName = if (platform.uppercase() == "APP") "GCES Hostel App" else "GCES Hostel Staff Portal"

        val emailBody = """
            <html>
            <body style="font-family: Arial, sans-serif; line-height: 1.6; color: #333;">
                <div style="max-width: 600px; margin: 0 auto; padding: 20px; border: 1px solid #e0e0e0; border-radius: 8px;">
                    <h2 style="color: #2c3e50; text-align: center;">Reset Your Password</h2>
                    <p>Hello,</p>
                    <p>You requested a password reset for the <strong>$serviceName</strong>.</p>
                    <p>Use the following 6-character Secure OTP to reset your password:</p>
                    
                    <div style="background-color: #f8f9fa; padding: 15px; border-radius: 6px; text-align: center; margin: 20px 0;">
                        <span style="font-family: monospace; font-size: 32px; font-weight: bold; letter-spacing: 8px; color: #007bff; padding-left: 8px;">$token</span>
                    </div>
                    
                    <p>This code is valid for <strong>20 minutes</strong>.</p>
                    <p style="font-size: 12px; color: #777; margin-top: 30px; text-align: center;">If you did not request this, please ignore this email.</p>
                </div>
            </body>
            </html>
        """.trimIndent()

        emailService.sendEmail(email, "Password Reset Request", emailBody)
    }

    @Transactional
    fun resetPassword(token: String, newPassword: String) {
        val user = userRepository.findByResetPasswordToken(token).orElseThrow {
            PermissionDeniedException("Invalid password reset token")
        }

        val expiry = user.resetPasswordTokenExpiry
            ?: throw PermissionDeniedException("Password reset token has expired or was never issued")
        if (expiry.isBefore(LocalDateTime.now())) {
            throw PermissionDeniedException("Password reset token has expired")
        }

        user.password = passwordEncoder.encode(newPassword)
        user.resetPasswordToken = null
        user.resetPasswordTokenExpiry = null
        userRepository.save(user)

        // Revoke all active sessions & refresh tokens on password reset
        sessionRepository.findByUserIdAndIsActive(user.id, true).forEach { s ->
            s.sessionId?.let { jwtAuthenticationFilter.invalidateSessionCache(it) }
        }
        refreshTokenRepository.deleteByUserId(user.id)
        sessionRepository.invalidateAllUserSessions(user.id)
    }

    @Transactional(readOnly = true)
    fun verifyStudentDetails(request: VerifyStudentRequest): Boolean {
        val user = userRepository.findByIdentifier(request.registerNo) ?: return false

        // Verify password matches the stored hash (same as login flow)
        if (user.password == null ||
            !passwordEncoder.matches(request.password, user.password)
        ) {
            return false
        }

        return true
    }

    @Transactional(readOnly = true)
    fun getStudentDetailsForExternal(identifier: String): Map<String, Any?>? {
        val user = userRepository.findByIdentifier(identifier.trim()) as? com.barath.gceshostelserver.data.entity.StudentEntity
            ?: return null
        val regNo = user.rollNumber?.toString() ?: user.id
        return mapOf(
            "name" to user.name,
            "registerNo" to regNo,
            "rollNo" to regNo,
            "department" to user.dept,
            "gender" to user.gender,
            "currentYear" to user.year,
            "emailId" to user.email
        )
    }
}

