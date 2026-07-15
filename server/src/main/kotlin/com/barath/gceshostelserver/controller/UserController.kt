package com.barath.gceshostelserver.controller

import com.barath.common.dto.ApiResponse
import com.barath.common.dto.FcmTokenRequest
import com.barath.gceshostelserver.data.mapper.toDomain
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.monitoring.Timed
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/user")
class UserController(
    private val userRepository: UserRepository,
    private val jwtUtils: com.barath.gceshostelserver.security.JwtUtils,
    private val adminService: com.barath.gceshostelserver.service.AdminService
) {

    @Timed
    @GetMapping("/me")
    fun getProfile(@RequestHeader("Authorization") authHeader: String): ResponseEntity<ApiResponse<com.barath.common.data.User>> {
        val token = authHeader.replace("Bearer ", "")
        if (!jwtUtils.validateToken(token)) {
            return ResponseEntity.status(401).body(ApiResponse(false, message = "Invalid Token"))
        }
        val userId = jwtUtils.getUserIdFromToken(token)
        // Use EntityGraph query to eagerly load lazy collections in a single query
        val userEntity = userRepository.findProfileById(userId).orElse(null)
            ?: return ResponseEntity.badRequest().body(ApiResponse(false, message = "User not found"))

        val domainUser = userEntity.toDomain()
        return ResponseEntity.ok(ApiResponse(true, message = "Profile Fetched", data = domainUser))
    }

    @Timed
    @PostMapping("/fcm-token")
    fun updateFcmToken(@RequestBody request: FcmTokenRequest): ResponseEntity<ApiResponse<String>> {
        val user = userRepository.findById(request.userId).orElse(null)
            ?: return ResponseEntity.badRequest().body(ApiResponse(false, message = "User not found"))

        user.fcmToken = request.token
        userRepository.save(user)
        return ResponseEntity.ok(ApiResponse(true, message = "Token Synced", data = "Success"))
    }

    @GetMapping("/my-audit-logs")
    fun getMyAuditLogs(
        @com.barath.gceshostelserver.security.CurrentUserId userId: String
    ): ResponseEntity<ApiResponse<List<com.barath.common.dto.AdminLogEntryDTO>>> {
        val logs = adminService.getStudentAuditLogs(userId)
        return ResponseEntity.ok(ApiResponse(success = true, data = logs))
    }

    @DeleteMapping("/my-audit-logs/{logId}")
    fun clearMyAuditLog(
        @com.barath.gceshostelserver.security.CurrentUserId userId: String,
        @PathVariable logId: Long
    ): ResponseEntity<ApiResponse<String>> {
        val message = adminService.clearAdminLog(logId, userId)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }
}
