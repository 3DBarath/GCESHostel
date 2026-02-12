package com.barath.gceshostelserver.controller

import com.barath.common.dto.ApiResponse
import com.barath.common.dto.FcmTokenRequest
import com.barath.gceshostelserver.repository.UserRepository
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/user")
class UserController(
    private val userRepository: UserRepository,
    private val jwtUtils: com.barath.gceshostelserver.security.JwtUtils
) {

    @GetMapping("/me")
    fun getProfile(@RequestHeader("Authorization") authHeader: String): ResponseEntity<ApiResponse<com.barath.gceshostelserver.data.entity.UserEntity>> {
        val token = authHeader.replace("Bearer ", "")
        if (!jwtUtils.validateToken(token)) {
            return ResponseEntity.status(401).body(ApiResponse(false, message = "Invalid Token"))
        }
        val userId = jwtUtils.getUserIdFromToken(token)
        val user = userRepository.findById(userId).orElse(null)
            ?: return ResponseEntity.badRequest().body(ApiResponse(false, message = "User not found"))

        // We return UserEntity, but ideally we should map to domain User or DTO.
        // However, looking at other controllers, they often return DTOs.
        // But AuthResponse uses User (domain).
        // Let's return ApiResponse<User>. Wait, ApiResponse is generic.
        // UserEntity is internal to server.
        // Let's use UserMapper if available.
        return ResponseEntity.ok(ApiResponse(true, message = "Profile Fetched", data = user))
    }

    @PostMapping("/fcm-token")
    fun updateFcmToken(@RequestBody request: FcmTokenRequest): ResponseEntity<ApiResponse<String>> {
        val user = userRepository.findById(request.userId).orElse(null)
            ?: return ResponseEntity.badRequest().body(ApiResponse(false, message = "User not found"))

        user.fcmToken = request.token
        userRepository.save(user)
        return ResponseEntity.ok(ApiResponse(true, message = "Token Synced", data = "Success"))
    }
}
