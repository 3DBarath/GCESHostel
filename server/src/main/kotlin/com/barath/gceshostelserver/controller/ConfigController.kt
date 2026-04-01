package com.barath.gceshostelserver.controller

import com.barath.gceshostelserver.repository.SystemSettingsRepository
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api")
class ConfigController(
    private val systemSettingsRepository: SystemSettingsRepository
) {
    private val logger = LoggerFactory.getLogger(ConfigController::class.java)

    @Value("\${app.update.min-required-version:1.0.0}")
    private lateinit var envMinRequiredVersion: String

    @GetMapping("/update-config")
    fun getUpdateConfig(): Map<String, String> {
        val version = try {
            val settings = systemSettingsRepository.findById("GLOBAL").orElse(null)
            settings?.appMinVersion ?: envMinRequiredVersion
        } catch (e: Exception) {
            logger.error("Failed to fetch min app version from DB, falling back to default: $envMinRequiredVersion", e)
            envMinRequiredVersion
        }
        return mapOf("min_required_minor" to version)
    }
}
