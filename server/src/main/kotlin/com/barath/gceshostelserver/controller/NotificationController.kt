package com.barath.gceshostelserver.controller

import com.barath.common.dto.ApiResponse
import com.barath.common.dto.NotificationRequest
import com.barath.common.dto.NotificationTargetRequest
import com.barath.gceshostelserver.service.FCMService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import jakarta.validation.Valid

@RestController
@RequestMapping("/api")
class NotificationController(
    private val fcmService: FCMService,
    private val userRepository: com.barath.gceshostelserver.repository.UserRepository
) {

    @PostMapping("/notifications/send")
    fun sendNotification(
        @Valid @RequestBody request: NotificationRequest
    ): ResponseEntity<ApiResponse<String>> {

        fcmService.sendNotification(request.targetUserId, request.title, request.body)
        return ResponseEntity.ok(ApiResponse(success = true, message = "Notification sent"))
    }

    @PostMapping("/notifications/broadcast")
    fun broadcastNotification(
        @Valid @RequestBody request: NotificationTargetRequest
    ): ResponseEntity<ApiResponse<String>> {
        val allTokens = mutableSetOf<String>()

        val roles = request.roles?.map { it.uppercase() } ?: emptyList()



        if (roles.isEmpty() || roles.contains("STUDENT")) {
            val studentTokens = userRepository.findTokensByListCriteria(
                years = request.years,
                depts = request.depts,
                genders = request.genders
            )
            allTokens.addAll(studentTokens)
        }


        if (roles.contains("STAFF")) {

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
