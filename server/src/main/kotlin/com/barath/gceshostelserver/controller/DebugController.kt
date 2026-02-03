package com.barath.gceshostelserver.controller

import com.barath.gceshostelserver.service.SmartFoodSchedulerService
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/debug")
class DebugController(
    private val reminderScheduler: SmartFoodSchedulerService
) {

    @PostMapping("/trigger/6pm")
    fun triggerFirstReminder() {
        reminderScheduler.sendFirstReminder()
    }

    @PostMapping("/trigger/7pm")
    fun triggerSecondReminder() {
        reminderScheduler.sendSecondReminder()
    }

    @PostMapping("/trigger/8pm")
    fun triggerFinalReminder() {
        reminderScheduler.sendFinalReminder()
    }

    @PostMapping("/trigger/snap")
    fun snapp() {
        reminderScheduler.takeSnapshot()
    }
}
