package com.barath.gceshostelserver.controller

import com.barath.common.dto.ApiResponse
import com.barath.common.dto.FcmTokenRequest
import com.barath.common.dto.NotificationRequest
import com.barath.gceshostelserver.service.FCMService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.security.Principal

@RestController
@RequestMapping("/api")
class NotificationController(
    private val fcmService: FCMService,
    private val userRepository: com.barath.gceshostelserver.repository.UserRepository
) {

    @PostMapping("/user/fcm-token")
    fun updateFcmToken(
        @RequestBody request: FcmTokenRequest,
        principal: Principal
    ): ResponseEntity<ApiResponse<String>> {
        // In a real app, use the Principal to get the ID. 
        // For now, assuming the principal.name IS the userId (from Basic Auth)
        fcmService.updateFcmToken(principal.name, request.token)
        return ResponseEntity.ok(ApiResponse(success = true, message = "Token updated"))
    }

    @PostMapping("/notifications/send")
    fun sendNotification(
        @RequestBody request: NotificationRequest
    ): ResponseEntity<ApiResponse<String>> {
        // TODO: Add Admin check here
        fcmService.sendNotification(request.targetUserId, request.title, request.body)
        return ResponseEntity.ok(ApiResponse(success = true, message = "Notification sent"))
    }

    @PostMapping("/notifications/broadcast")
    fun broadcastNotification(
        @RequestBody request: com.barath.common.dto.NotificationTargetRequest
    ): ResponseEntity<ApiResponse<String>> {
        val allTokens = mutableSetOf<String>()

        val roles = request.roles?.map { it.uppercase() } ?: emptyList()

        // 1. Fetch Student Tokens
        // If "roles" is null/empty OR contains "STUDENT", we check student filters
        if (roles.isEmpty() || roles.contains("STUDENT")) {
            val studentTokens = userRepository.findTokensByListCriteria(
                years = request.years,
                depts = request.depts,
                genders = request.genders
            )
            allTokens.addAll(studentTokens)
        }

        // 2. Fetch Staff Tokens
        if (roles.contains("STAFF")) {
            // Note: Staff don't have year/dept filters in this simple implementation
            val staffTokens = userRepository.findAllStaffTokens()
            allTokens.addAll(staffTokens)
        }

        if (allTokens.isEmpty()) {
            return ResponseEntity.ok(ApiResponse(success = false, message = "No users found matching criteria"))
        }

        fcmService.sendMulticastNotification(
            tokens = allTokens.toList(),
            title = request.title,
            body = request.body
        )

        return ResponseEntity.ok(ApiResponse(success = true, message = "Broadcast queued for ${allTokens.size} users"))
    }
}
