package com.barath.gceshostelserver.controller

import com.barath.common.dto.MenuRequest
import com.barath.common.dto.MenuResponse
import com.barath.common.dto.MessageResponse
import com.barath.gceshostelserver.data.mapper.toDomain
import com.barath.gceshostelserver.repository.UserRepository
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

    @PostMapping
    fun createOrUpdateMenu(@RequestBody request: MenuRequest): ResponseEntity<Any> {
        val userOpt = userRepository.findById(request.userId)
        if (userOpt.isEmpty) {
            return ResponseEntity.status(401).body(MessageResponse("User not found"))
        }

        val user = userOpt.get().toDomain()
        // Check if user has permission to edit menu (HEAD student)
        if (!user.permission.menuPermission.canEdit) {
            return ResponseEntity.status(403).body(MessageResponse("Permission Denied: Only HEAD students can edit the menu"))
        }

        val response = menuService.createOrUpdateMenu(request)
        return ResponseEntity.ok(response)
    }

    @GetMapping("/today")
    fun getMenuForToday(): ResponseEntity<List<MenuResponse>> {
        val today = LocalDate.now()
        val menus = menuService.getMenuForDate(today)
        return ResponseEntity.ok(menus)
    }

    @GetMapping("/tomorrow")
    fun getMenuForTomorrow(): ResponseEntity<List<MenuResponse>> {
        val tomorrow = LocalDate.now().plusDays(1)
        val menus = menuService.getMenuForDate(tomorrow)
        return ResponseEntity.ok(menus)
    }

    @GetMapping("/{date}")
    fun getMenuForDate(@PathVariable date: String): ResponseEntity<List<MenuResponse>> {
        return try {
            val localDate = LocalDate.parse(date)
            val menus = menuService.getMenuForDate(localDate)
            ResponseEntity.ok(menus)
        } catch (e: Exception) {
            ResponseEntity.badRequest().build()
        }
    }
}