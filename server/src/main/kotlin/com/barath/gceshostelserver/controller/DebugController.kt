package com.barath.gceshostelserver.controller

import com.barath.gceshostelserver.service.SmartFoodSchedulerService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.beans.factory.annotation.Value

@RestController
@RequestMapping("/api/debug")
class DebugController(
    private val schedulerService: SmartFoodSchedulerService,
    @Value("\${app.version:0.0.1-SNAPSHOT}") private val appVersion: String
) {

    @GetMapping("/version")
    fun getVersion(): String {
        return appVersion
    }

    @GetMapping("/notify/1")
    fun triggerFirstReminder() {
        schedulerService.sendEveningReminder()
    }

    @GetMapping("/notify/2")
    fun triggerSecondReminder() {
        schedulerService.sendUnverifiedReminder()
    }

    @GetMapping("/notify/3")
    fun triggerFinalReminder() {
        schedulerService.sendReminderToUnverified()
    }

    @PostMapping("/trigger/snap")
    fun triggerSnapshot() {
        schedulerService.takeSnapshot()
    }

    @GetMapping("/alive")
    fun alive(): String {
        return "SERVER ALIVE"
    }
}
