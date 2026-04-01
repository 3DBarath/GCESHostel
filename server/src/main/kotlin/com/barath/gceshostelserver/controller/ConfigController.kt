package com.barath.gceshostelserver.controller

import com.barath.gceshostelserver.repository.SystemSettingsRepository
import jakarta.annotation.PostConstruct
import org.springframework.beans.factory.annotation.Value
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api")
class ConfigController(
    private val systemSettingsRepository: SystemSettingsRepository
) {

    @Value("\${app.update.min-required-version:1.0.0}")
    private lateinit var envMinRequiredVersion: String

    @Volatile
    private var minRequiredVersion: String = "1.0.0"

    @PostConstruct
    fun init() {
        minRequiredVersion = envMinRequiredVersion
        updateVersionCache()
    }

    @Scheduled(fixedRateString = "\${app.update.config.refresh-ms:300000}") // 5 minutes default
    fun updateVersionCache() {
        try {
            val settings = systemSettingsRepository.findById("GLOBAL").orElse(null)
            if (settings != null) {
                minRequiredVersion = settings.appMinVersion
            }
        } catch (e: Exception) {
            // Log or ignore errors related to DB connect during DB migrations / initialization
        }
    }

    @GetMapping("/update-config")
    fun getUpdateConfig(): Map<String, String> {
        return mapOf("min_required_minor" to minRequiredVersion)
    }
}
