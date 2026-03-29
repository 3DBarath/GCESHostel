package com.barath.gceshostelserver.controller

import org.springframework.beans.factory.annotation.Value
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api")
class ConfigController {

    @Value("\${app.update.min-required-version:1.0.0}")
    private lateinit var minRequiredVersion: String

    @GetMapping("/update-config")
    fun getUpdateConfig(): Map<String, String> {
        return mapOf("min_required_minor" to minRequiredVersion)
    }
}
