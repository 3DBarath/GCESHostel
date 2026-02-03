package com.barath.gceshostelserver.controller

import com.barath.common.dto.AnnouncementRequest
import com.barath.common.dto.AnnouncementResponse
import com.barath.common.dto.ApiResponse
import com.barath.gceshostelserver.service.AnnouncementService
import org.springframework.web.bind.annotation.RequestBody

//@RestController
//@RequestMapping("/api/announcement")
class AnnouncementController(
    private val announcementService: AnnouncementService
) {

    //    @PostMapping
    fun createAnnouncement(@RequestBody request: AnnouncementRequest): ApiResponse<String> {
        val resultMessage = announcementService.sendAnnouncement(request)
        return ApiResponse(success = true, message = resultMessage)
    }

    //    @GetMapping
    fun getAnnouncements(principal: java.security.Principal): ApiResponse<List<AnnouncementResponse>> {
        val announcements = announcementService.getAnnouncements(principal.name)
        return ApiResponse(success = true, data = announcements)
    }
}
