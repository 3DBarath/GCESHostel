package com.barath.gceshostelserver.controller

import com.barath.common.dto.AuthResponse
import com.barath.common.dto.LoginRequest
import com.barath.gceshostelserver.data.mapper.toDomain
import com.barath.gceshostelserver.repository.UserRepository
import org.springframework.http.ResponseEntity
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api")
class LoginController(
    private val repository: UserRepository,
    private val passwordEncoder: PasswordEncoder,
    private val jwtUtils: com.barath.gceshostelserver.security.JwtUtils
) {

    @PostMapping("/login")
    fun login(@RequestBody loginRequest: LoginRequest): ResponseEntity<AuthResponse> {
        return repository.findById(loginRequest.id).map { userEntity ->
            // Cast to StudentEntity to access password field
            if (userEntity is com.barath.gceshostelserver.data.entity.StudentEntity) {
                // Use BCrypt to validate password
                if (passwordEncoder.matches(loginRequest.password, userEntity.password)) {
                    // Update FCM token if provided
                    if (!loginRequest.fcmToken.isNullOrBlank()) {
                        userEntity.fcmToken = loginRequest.fcmToken
                        repository.save(userEntity)
                    }
                    
                    // Generate JWT Token
                    val token = jwtUtils.generateToken(userEntity.id, userEntity.admin_level)
                    
                    ResponseEntity.ok(AuthResponse(success = true, user = userEntity.toDomain(), token = token))
                } else {
                    ResponseEntity.ok(AuthResponse(message = "Incorrect Password"))
                }
            } else {
                // Staff login - currently not supported in this endpoint
                ResponseEntity.ok(AuthResponse(message = "Staff login not supported"))
            }
        }.orElse(
            ResponseEntity.ok(AuthResponse(message = "User not found"))
        )
    }

    @GetMapping("/log")
    fun log(): String {
        return "hi"
    }
}
