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
    private val fcmService: FCMService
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
}
