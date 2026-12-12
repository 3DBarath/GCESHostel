package com.barath.gceshostelserver.controller

import com.barath.common.dto.ApiResponse
import com.barath.gceshostelserver.security.CurrentUserId
import com.barath.gceshostelserver.service.appsettings.ApplicationSettingsService
import com.barath.gceshostelserver.service.appsettings.ApplicationSettingsService.AuditView
import com.barath.gceshostelserver.service.appsettings.ApplicationSettingsService.ChangeRequest
import com.barath.gceshostelserver.service.appsettings.ApplicationSettingsService.SettingView
import com.barath.gceshostelserver.service.appsettings.ApplicationSettingsService.SettingsOverview
import org.springframework.http.CacheControl
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

/**
 * Application settings of Mess Reduction and Outpass, for GCES Office. Limited to
 * STAFF_ADMIN and DEV_ADMIN in SecurityConfig and again in the service.
 */
@RestController
class ApplicationSettingsController(private val settings: ApplicationSettingsService) {

    @GetMapping("/api/office/app-settings")
    fun overview(@CurrentUserId actor: String): ResponseEntity<ApiResponse<SettingsOverview>> =
        ok(settings.overview(actor))

    @GetMapping("/api/office/app-settings/history")
    fun history(@CurrentUserId actor: String, @RequestParam(defaultValue = "100") limit: Int): ResponseEntity<ApiResponse<List<AuditView>>> =
        ok(settings.history(actor, limit))

    @PutMapping("/api/office/app-settings/{app}/{key}")
    fun change(
        @CurrentUserId actor: String,
        @PathVariable app: String,
        @PathVariable key: String,
        @RequestBody request: ChangeRequest
    ): ResponseEntity<ApiResponse<SettingView>> = ok(settings.change(actor, app, key, request), "Saved")

    private fun <T> ok(data: T, message: String = "OK"): ResponseEntity<ApiResponse<T>> =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse(success = true, message = message, data = data))
}
