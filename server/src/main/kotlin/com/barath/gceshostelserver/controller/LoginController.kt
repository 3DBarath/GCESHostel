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
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.DelicateCoroutinesApi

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

    @OptIn(DelicateCoroutinesApi::class)
    @PostMapping("/login")
    fun login(@RequestBody loginRequest: LoginRequest): ResponseEntity<AuthResponse> {
        var attempts = 0
        val maxAttempts = 3
        
        while (attempts < maxAttempts) {
            try {
                var postCommitActions: List<Runnable> = emptyList()

                val response = transactionTemplate.execute {
                    val localNotifications = mutableListOf<Runnable>()

                    // TODO(CLEANUP): Remove 'id' fallback after app vNEXT is fully rolled out
                    val loginIdentifier = loginRequest.identifier.ifBlank { loginRequest.id }
                    val userEntity = repository.findByIdentifier(loginIdentifier)

                    if (userEntity != null) {
                        
                        println("DEBUG: User found: ${userEntity.id}, type: ${userEntity::class.simpleName}")
                        println("DEBUG: User has password: ${userEntity.password != null}")
                        
                        // Check password for any user type (Student or Staff)
                        if (userEntity.password != null && passwordEncoder.matches(loginRequest.password, userEntity.password)) {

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

                            val currentDeviceId = loginRequest.deviceId ?: "unknown"
                            sessionRepository.invalidateOtherDeviceSessions(userEntity.id, currentDeviceId)

                            val newSession = SessionEntity(
                                userId = userEntity.id,
                                deviceId = loginRequest.deviceId ?: "unknown",
                                accessToken = "",
                                isActive = true
                            )
                            val savedSession = sessionRepository.save(newSession)
                            val token = jwtUtils.generateToken(
                                userId = userEntity.id,
                                role = userEntity.role ?: "STUDENT", // Fallback for safety
                                sessionId = savedSession.sessionId
                            )
                            if (savedSession.sessionId == null) {
                                throw IllegalStateException("SessionId must not be null after session creation")
                            }
                            val refreshToken = java.util.UUID.randomUUID().toString()
                            val refreshTokenEntity = com.barath.gceshostelserver.entity.RefreshTokenEntity(
                                token = refreshToken,
                                userId = userEntity.id,
                                expiresAt = java.time.LocalDateTime.now().plusDays(365)
                            )
                            refreshTokenRepository.save(refreshTokenEntity)

                            savedSession.accessToken = token
                            sessionRepository.save(savedSession)

                            // Async updates: fcmToken, lastLogin, and Welcome Notification
                            val fcmToken = loginRequest.fcmToken
                            // Use GlobalScope here because we want this update to be application-scoped
                            // and survive the request lifecycle even if the HTTP response is sent immediately.
                            GlobalScope.launch(Dispatchers.IO) {
                                try {
                                    transactionTemplate.execute {
                                        repository.findById(userEntity.id).ifPresent { user ->
                                            if (!fcmToken.isNullOrBlank()) user.fcmToken = fcmToken
                                            user.lastLogin = java.time.LocalDateTime.now()
                                            repository.save(user)
                                        }
                                    }
                                    fcmService.sendNotification(
                                        targetUserId = userEntity.id,
                                        title = "Welcome",
                                        body = "Welcome back, ${userEntity.name}!"
                                    )
                                } catch (e: Exception) {
                                    println("Async login update failed: ${e.message}")
                                }
                            }

                            println("DEBUG: About to call toDomain() on ${userEntity::class.simpleName}")
                            val domainUser = userEntity.toDomain()
                            
                            return@execute ResponseEntity.ok(
                                AuthResponse(
                                    success = true,
                                    user = domainUser,
                                    token = token,
                                    refreshToken = refreshToken
                                )
                            )
                        } else {
                            return@execute ResponseEntity.ok(AuthResponse(message = "Incorrect Password"))
                        }
                    } else {
                        return@execute ResponseEntity.ok(AuthResponse(message = "Incorrect username"))
                    }
                }

                return response!!
                
            } catch (e: org.springframework.orm.ObjectOptimisticLockingFailureException) {
                attempts++
                if (attempts >= maxAttempts) {
                    println("ERROR in login after $maxAttempts attempts: ${e.message}")
                    return ResponseEntity.status(500).body(AuthResponse(success = false, message = "Server busy, please try again."))
                }
                // Small delay and then retry
                Thread.sleep(100)
            } catch (e: Exception) {
                println("ERROR in login: ${e.message}")
                e.printStackTrace()
                return ResponseEntity.status(500).body(AuthResponse(success = false, message = e.message ?: "Login Failed"))
            }
        }
        return ResponseEntity.status(500).body(AuthResponse(success = false, message = "Login Failed"))
    }

}
