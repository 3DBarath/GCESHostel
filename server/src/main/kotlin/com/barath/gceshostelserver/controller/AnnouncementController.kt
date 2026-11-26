package com.barath.gceshostelserver.controller

import com.barath.common.dto.AnnouncementPagedResponse
import com.barath.common.dto.AnnouncementRequest
import com.barath.common.dto.ApiResponse
import com.barath.gceshostelserver.service.AnnouncementService
import org.springframework.web.bind.annotation.*
import jakarta.validation.Valid

@RestController
@RequestMapping("/api/announcement")
class AnnouncementController(
    private val announcementService: AnnouncementService
) {

    @PostMapping
    fun createAnnouncement(
        @com.barath.gceshostelserver.security.CurrentUserId userId: String,
        @Valid @RequestBody request: AnnouncementRequest
    ): ApiResponse<String> {
        val resultMessage = announcementService.sendAnnouncement(userId, request)
        return ApiResponse(success = true, message = resultMessage)
    }

    @GetMapping("", "/paged")
    fun getAnnouncements(
        @com.barath.gceshostelserver.security.CurrentUserId userId: String,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ): ApiResponse<AnnouncementPagedResponse> {
        val result = announcementService.getAnnouncements(userId, page, size)
        return ApiResponse(success = true, data = result)
    }
}
