package com.barath.gceshostelserver.controller

import com.barath.common.dto.ApiResponse
import com.barath.common.dto.FcmTokenRequest
import com.barath.gceshostelserver.data.mapper.toDomain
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
    fun getProfile(@RequestHeader("Authorization") authHeader: String): ResponseEntity<ApiResponse<com.barath.common.data.User>> {
        val token = authHeader.replace("Bearer ", "")
        if (!jwtUtils.validateToken(token)) {
            return ResponseEntity.status(401).body(ApiResponse(false, message = "Invalid Token"))
        }
        val userId = jwtUtils.getUserIdFromToken(token)
        val userEntity = userRepository.findById(userId).orElse(null)
            ?: return ResponseEntity.badRequest().body(ApiResponse(false, message = "User not found"))

        val domainUser = userEntity.toDomain()
        return ResponseEntity.ok(ApiResponse(true, message = "Profile Fetched", data = domainUser))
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
