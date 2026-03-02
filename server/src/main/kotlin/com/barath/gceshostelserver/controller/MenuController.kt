package com.barath.gceshostelserver.controller

import com.barath.common.dto.ApiResponse
import com.barath.common.dto.MenuResponse
import com.barath.common.dto.WeeklyMenuDto
import com.barath.common.dto.WeeklyMenuUpdateRequest
import com.barath.common.exception.PermissionDeniedException
import com.barath.gceshostelserver.data.mapper.toDomain
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.getOrThrow
import com.barath.gceshostelserver.service.MenuService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.time.LocalDate

@RestController
@RequestMapping("/api/menu")
class MenuController(
    private val menuService: MenuService,
    private val userRepository: UserRepository
) {

    @GetMapping("/weekly")
    fun getWeeklyMenu(): ResponseEntity<ApiResponse<List<WeeklyMenuDto>>> {
        val menu = menuService.getWeeklyMenu()
        return ResponseEntity.ok()
            .cacheControl(org.springframework.http.CacheControl.maxAge(1, java.util.concurrent.TimeUnit.HOURS))
            .body(ApiResponse(success = true, data = menu))
    }

    @PostMapping("/weekly")
    fun updateWeeklyMenu(@RequestBody request: WeeklyMenuUpdateRequest): ResponseEntity<ApiResponse<String>> {
        val user = userRepository.getOrThrow(request.userId, "User").toDomain()

        if (!user.permission.menuPermission.canEdit) {
            throw PermissionDeniedException("Permission Denied: Only HEAD students can edit the menu")
        }

        val response = menuService.updateWeeklyMenu(request)
        return ResponseEntity.ok(ApiResponse(success = true, message = response, data = response))
    }

    @GetMapping("/today")
    fun getMenuForToday(): ResponseEntity<ApiResponse<List<MenuResponse>>> {
        val today = LocalDate.now()
        val menus = menuService.getMenuForDate(today)
        return ResponseEntity.ok(ApiResponse(success = true, data = menus))
    }

    @GetMapping("/tomorrow")
    fun getMenuForTomorrow(): ResponseEntity<ApiResponse<List<MenuResponse>>> {
        val tomorrow = LocalDate.now().plusDays(1)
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