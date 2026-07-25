package com.barath.gceshostelserver.controller

import com.barath.common.dto.AuthResponse
import com.barath.common.dto.LoginRequest
import com.barath.gceshostelserver.service.AuthService
import org.slf4j.LoggerFactory
import org.springframework.http.ResponseEntity
import org.springframework.orm.ObjectOptimisticLockingFailureException
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import jakarta.validation.Valid

@RestController
@RequestMapping("/api")
class LoginController(
    private val authService: AuthService
) {

    private val log = LoggerFactory.getLogger(LoginController::class.java)

    @PostMapping("/login")
    fun login(@Valid @RequestBody loginRequest: LoginRequest): ResponseEntity<AuthResponse> {
        var attempts = 0
        val maxAttempts = 3

        while (attempts < maxAttempts) {
            try {
                // TODO(CLEANUP): Remove 'id' fallback after app vNEXT is fully rolled out
                val identifier = loginRequest.identifier.ifBlank { loginRequest.id }
                val deviceId = loginRequest.deviceId ?: "unknown"

                val authResponse = authService.login(
                    identifier = identifier,
                    password = loginRequest.password,
                    deviceId = deviceId,
                    fcmToken = loginRequest.fcmToken
                )

                return ResponseEntity.ok(authResponse)

            } catch (e: ObjectOptimisticLockingFailureException) {
                attempts++
                if (attempts >= maxAttempts) {
                    log.error("Login failed after {} attempts: {}", maxAttempts, e.message)
                    return ResponseEntity.status(500).body(AuthResponse(success = false, message = "Server busy, please try again."))
                }
                Thread.sleep(100)
            } catch (e: Exception) {
                log.error("Login error: {}", e.message)
                return ResponseEntity.status(500).body(AuthResponse(success = false, message = e.message ?: "Login Failed"))
            }
        }
        return ResponseEntity.status(500).body(AuthResponse(success = false, message = "Login Failed"))
    }

}
