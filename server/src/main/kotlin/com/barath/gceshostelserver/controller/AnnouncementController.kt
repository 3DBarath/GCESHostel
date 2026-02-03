package com.barath.gceshostelserver.controller

import com.barath.common.dto.AnnouncementRequest
import com.barath.common.dto.ApiResponse
import com.barath.gceshostelserver.service.AnnouncementService
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/announcement")
class AnnouncementController(
    private val announcementService: AnnouncementService
) {

    @PostMapping
    fun createAnnouncement(@RequestBody request: AnnouncementRequest): ApiResponse<String> {
        val resultMessage = announcementService.sendAnnouncement(request)
        return ApiResponse(success = true, message = resultMessage)
    }

    @org.springframework.web.bind.annotation.GetMapping
    fun getAnnouncements(principal: java.security.Principal): ApiResponse<List<com.barath.common.dto.AnnouncementResponse>> {
        // Assuming principal.name is the userId
        val announcements = announcementService.getAnnouncements(principal.name)
        return ApiResponse(success = true, data = announcements)
    }
}
