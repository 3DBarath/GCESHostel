package com.barath.gceshostelserver.controller

import com.barath.common.dto.ApiResponse
import com.barath.gceshostelserver.service.SmartFoodSchedulerService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Profile

@RestController
@RequestMapping("/api/debug")
@Profile("dev")
class DebugController(
    private val schedulerService: SmartFoodSchedulerService,
    @Value("\${app.version:0.0.1-SNAPSHOT}") private val appVersion: String
) {

    @GetMapping("/version")
    fun getVersion(): ApiResponse<String> {
        return ApiResponse(success = true, data = appVersion)
    }

    @GetMapping("/notify/1")
    fun triggerFirstReminder(): ApiResponse<String> {
        //schedulerService.sendEveningReminder()
        schedulerService.sendUnverifiedReminder()
        return ApiResponse(success = true, message = "Evening reminder triggered")
    }

    @GetMapping("/notify/2")
    fun triggerSecondReminder(): ApiResponse<String> {
        schedulerService.sendUnverifiedReminder0900()
        return ApiResponse(success = true, message = "Unverified reminder triggered")
    }

    @GetMapping("/notify/3")
    fun triggerFinalReminder(): ApiResponse<String> {
        schedulerService.sendReminderToUnverified()
        return ApiResponse(success = true, message = "Final reminder triggered")
    }

    @PostMapping("/trigger/snap")
    fun triggerSnapshot(): ApiResponse<String> {
        schedulerService.takeSnapshot()
        return ApiResponse(success = true, message = "System snapshot taken")
    }

    @GetMapping("/alive")
    fun alive(): String {
        return "SERVER ALIVE"
    }
}
