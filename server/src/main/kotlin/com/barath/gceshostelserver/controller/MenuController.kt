package com.barath.gceshostelserver.controller

import com.barath.common.dto.ApiResponse
import com.barath.common.dto.MenuResponse
import com.barath.common.dto.WeeklyMenuDto
import com.barath.common.dto.WeeklyMenuUpdateRequest
import com.barath.common.exception.PermissionDeniedException
import com.barath.gceshostelserver.data.entity.SystemSettingsEntity
import com.barath.gceshostelserver.data.mapper.toDomain
import com.barath.gceshostelserver.repository.SystemSettingsRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.getOrThrow
import com.barath.gceshostelserver.service.MenuService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import jakarta.validation.Valid
import java.time.LocalDate

@RestController
@RequestMapping("/api/menu")
class MenuController(
    private val menuService: MenuService,
    private val userRepository: UserRepository,
    private val systemSettingsRepository: SystemSettingsRepository
) {

    private fun fetchMenuVersion(): Int {
        return systemSettingsRepository.findById("GLOBAL")
            .orElse(SystemSettingsEntity())
            .menuVersion
    }

    @GetMapping("/weekly")
    fun getWeeklyMenu(): ResponseEntity<ApiResponse<List<WeeklyMenuDto>>> {
        val menu = menuService.getWeeklyMenu()
        val version = fetchMenuVersion()
        return ResponseEntity.ok()
            .cacheControl(org.springframework.http.CacheControl.maxAge(1, java.util.concurrent.TimeUnit.HOURS))
            .body(ApiResponse(success = true, data = menu, menuVersion = version))
    }

    @GetMapping("/version")
    fun getMenuVersion(): ResponseEntity<ApiResponse<Int>> {
        val version = fetchMenuVersion()
        return ResponseEntity.ok(ApiResponse(success = true, data = version, menuVersion = version))
    }

    @PostMapping("/weekly")
    fun updateWeeklyMenu(
        @com.barath.gceshostelserver.security.CurrentUserId userId: String,
        @Valid @RequestBody request: WeeklyMenuUpdateRequest
    ): ResponseEntity<ApiResponse<String>> {
        val user = userRepository.getOrThrow(userId, "User").toDomain()

        if (!user.permission.menuPermission.canEdit) {
            throw PermissionDeniedException("Permission Denied: Only HEAD students can edit the menu")
        }

        val response = menuService.updateWeeklyMenu(request)
        return ResponseEntity.ok(ApiResponse(success = true, message = response, data = response))
    }

    @GetMapping("/today")
    fun getMenuForToday(): ResponseEntity<ApiResponse<List<MenuResponse>>> {
        val today = LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"))
        val menus = menuService.getMenuForDate(today)
        return ResponseEntity.ok(ApiResponse(success = true, data = menus))
    }

    @GetMapping("/tomorrow")
    fun getMenuForTomorrow(): ResponseEntity<ApiResponse<List<MenuResponse>>> {
        val tomorrow = LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")).plusDays(1)
        val menus = menuService.getMenuForDate(tomorrow)
        return ResponseEntity.ok(ApiResponse(success = true, data = menus))
    }

    @GetMapping("/{date}")
    fun getMenuForDate(@PathVariable date: String): ResponseEntity<ApiResponse<List<MenuResponse>>> {
        val localDate = LocalDate.parse(date)
        val menus = menuService.getMenuForDate(localDate)
        return ResponseEntity.ok(ApiResponse(success = true, data = menus))
    }
}