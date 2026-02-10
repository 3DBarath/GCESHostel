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
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api")
class LoginController(
    private val repository: UserRepository,
    private val sessionRepository: SessionRepository,
    private val passwordEncoder: PasswordEncoder,
    private val jwtUtils: com.barath.gceshostelserver.security.JwtUtils,
    private val fcmService: FCMService
) {

    @PostMapping("/login")
    @Transactional
    fun login(@RequestBody loginRequest: LoginRequest): ResponseEntity<AuthResponse> {
        val userOptional = repository.findById(loginRequest.id)

        if (userOptional.isPresent) {
            val userEntity = userOptional.get()

            // Cast to StudentEntity to access password field
            if (userEntity is com.barath.gceshostelserver.data.entity.StudentEntity) {
                // Use BCrypt to validate password
                if (passwordEncoder.matches(loginRequest.password, userEntity.password)) {

                    // Check if profile is complete
                    if (!userEntity.isProfileComplete) {
                        // Generate temporary onboarding token
                        val tempToken = jwtUtils.generateTempToken(userEntity.id)
                        return ResponseEntity.ok(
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
                            try {
                                fcmService.sendDataNotification(
                                    targetUserId = userEntity.id,
                                    data = mapOf(
                                        "action" to "SESSION_REVOKED",
                                        "reason" to "New login on another device"
                                    )
                                )
                            } catch (e: Exception) {
                                println("Failed to send session revocation notification: ${e.message}")
                            }
                        }
                    }

                    // Create new session
                    val newSession = SessionEntity(
                        userId = userEntity.id,
                        deviceId = loginRequest.deviceId ?: "unknown",
                        accessToken = "", // Will be set after token generation
                        isActive = true
                    )
                    val savedSession = sessionRepository.save(newSession)

                    // Update FCM token if provided
                    if (!loginRequest.fcmToken.isNullOrBlank()) {
                        userEntity.fcmToken = loginRequest.fcmToken
                    }
                    
                    // Update last login timestamp
                    userEntity.lastLogin = java.time.LocalDateTime.now()
                    repository.save(userEntity)

                    // Generate JWT Token with sessionId
                    val token = jwtUtils.generateToken(
                        userId = userEntity.id,
                        role = userEntity.admin_level,
                        sessionId = savedSession.sessionId
                    )

                    // Update session with token
                    savedSession.accessToken = token
                    sessionRepository.save(savedSession)

                    return ResponseEntity.ok(AuthResponse(success = true, user = userEntity.toDomain(), token = token))
                } else {
                    return ResponseEntity.ok(AuthResponse(message = "Incorrect Password"))
                }
            } else {
                return ResponseEntity.ok(AuthResponse(message = "Staff login not supported"))
            }
        } else {
            return ResponseEntity.ok(AuthResponse(message = "User not found"))
        }
    }

    @GetMapping("/log")
    fun log(): String {
        return "hi"
    }
}
