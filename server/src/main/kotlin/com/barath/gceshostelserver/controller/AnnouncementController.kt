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
    fun createAnnouncement(@Valid @RequestBody request: AnnouncementRequest): ApiResponse<String> {
        val resultMessage = announcementService.sendAnnouncement(request)
        return ApiResponse(success = true, message = resultMessage)
    }

    @GetMapping
    fun getAnnouncements(
        principal: java.security.Principal,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ): ApiResponse<AnnouncementPagedResponse> {
        val result = announcementService.getAnnouncements(principal.name, page, size)
        return ApiResponse(success = true, data = result)
    }
}
