package com.barath.gceshostelserver.controller

import com.barath.common.dto.AuthResponse
import com.barath.common.dto.LoginRequest
import com.barath.gceshostelserver.data.entity.SessionEntity
import com.barath.gceshostelserver.data.mapper.toDomain
import com.barath.gceshostelserver.repository.SessionRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.service.FCMService
import org.springframework.http.ResponseEntity
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api")
class LoginController(
    private val repository: UserRepository,
    private val sessionRepository: SessionRepository,
    private val passwordEncoder: PasswordEncoder,
    private val jwtUtils: com.barath.gceshostelserver.security.JwtUtils,
    private val fcmService: FCMService,
    private val refreshTokenRepository: com.barath.gceshostelserver.repository.RefreshTokenRepository,
    private val transactionTemplate: org.springframework.transaction.support.TransactionTemplate
) {

    @PostMapping("/login")
    fun login(@RequestBody loginRequest: LoginRequest): ResponseEntity<AuthResponse> {
        // List to hold post-commit actions (e.g., notifications)
        // We use a var here so that if the transaction retries, we only execute the actions from the LAST (successful) attempt.
        var postCommitActions: List<Runnable> = emptyList()

        val response = transactionTemplate.execute {
            val localNotifications = mutableListOf<Runnable>()

            val userOptional = repository.findById(loginRequest.id)

            if (userOptional.isPresent) {
                val userEntity = userOptional.get()

                if (userEntity is com.barath.gceshostelserver.data.entity.StudentEntity) {
                    if (passwordEncoder.matches(loginRequest.password, userEntity.password)) {

                        if (!userEntity.isProfileComplete) {
                            val tempToken = jwtUtils.generateTempToken(userEntity.id)
                            return@execute ResponseEntity.ok(
                                AuthResponse(
                                    success = false,
                                    message = "ONBOARDING_REQUIRED",
                                    token = tempToken,
                                    user = null
                                )
                            )
                        }

                        val existingSessions = sessionRepository.findByUserIdAndIsActive(userEntity.id, true)
                        if (existingSessions.isNotEmpty()) {
                            sessionRepository.invalidateAllUserSessions(userEntity.id)

                            existingSessions.forEach { oldSession ->
                                // We do not send SESSION_REVOKED notification here because:
                                // 1. The UserEntity only stores one FCM token.
                                // 2. We just updated (or are about to update) that token to the CURRENT device's token.
                                // 3. Sending a notification to userId now targets the CURRENT device, causing an immediate logout loop.
                                // The old session will naturally fail with 401 on next request.
                            }
                        }

                        val newSession = SessionEntity(
                            userId = userEntity.id,
                            deviceId = loginRequest.deviceId ?: "unknown",
                            accessToken = "",
                            isActive = true
                        )
                        val savedSession = sessionRepository.save(newSession)

                        if (!loginRequest.fcmToken.isNullOrBlank()) {
                            userEntity.fcmToken = loginRequest.fcmToken
                        }

                        userEntity.lastLogin = java.time.LocalDateTime.now()
                        repository.save(userEntity)

                        val token = jwtUtils.generateToken(
                            userId = userEntity.id,
                            role = userEntity.admin_level,
                            sessionId = savedSession.sessionId
                        )
                        if (savedSession.sessionId == null) {
                            throw IllegalStateException("SessionId must not be null after session creation")
                        }
                        val refreshToken = java.util.UUID.randomUUID().toString()
                        val refreshTokenEntity = com.barath.gceshostelserver.entity.RefreshTokenEntity(
                            token = refreshToken,
                            userId = userEntity.id,
                            expiresAt = java.time.LocalDateTime.now().plusDays(7)
                        )
                        refreshTokenRepository.save(refreshTokenEntity)

                        savedSession.accessToken = token
                        sessionRepository.save(savedSession)

                        // Queue Welcome Notification
                        localNotifications.add {
                            try {
                                fcmService.sendNotification(
                                    targetUserId = userEntity.id,
                                    title = "Welcome",
                                    body = "Welcome back, ${userEntity.name}!"
                                )
                            } catch (e: Exception) {
                                println("Failed to send welcome notification: ${e.message}")
                            }
                        }
                        
                        // Assign local actions to outer var before returning
                        postCommitActions = localNotifications

                        return@execute ResponseEntity.ok(
                            AuthResponse(
                                success = true,
                                user = userEntity.toDomain(),
                                token = token,
                                refreshToken = refreshToken
                            )
                        )
                    } else {
                        return@execute ResponseEntity.ok(AuthResponse(message = "Incorrect Password"))
                    }
                } else {
                    return@execute ResponseEntity.ok(AuthResponse(message = "Staff login not supported"))
                }
            } else {
                return@execute ResponseEntity.ok(AuthResponse(message = "Incorrect username"))
            }
        }

        postCommitActions.forEach { it.run() }

        return response!!
    }

}
