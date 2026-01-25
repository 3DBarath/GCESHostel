package com.barath.gceshostelserver.controller


import com.barath.common.data.Menu
import com.barath.common.dto.MenuResponse
import com.barath.common.dto.MessageResponse
import com.barath.gceshostelserver.data.mapper.toDomain
import com.barath.gceshostelserver.data.mapper.toEntity
import com.barath.gceshostelserver.repository.MenuRepository
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api")
class MenuController(private val menuRepository: MenuRepository) {

    @PostMapping("/get_all_menu")
    fun getWeeklyMenu(): ResponseEntity<MenuResponse> {
        val menuEntity = menuRepository.findAll()
        if (menuEntity.isEmpty()) ResponseEntity.ok(MenuResponse(message = "Menu is not Entered by Admin"))
        val menu = menuEntity.map { menuEntity ->
            menuEntity.toDomain()
        }
        return ResponseEntity.ok(MenuResponse(success = true, message = "Data Loaded", menu))
    }

    @PostMapping("/update_menu")
    fun updateMenu(@RequestBody updatedMenu: Menu): ResponseEntity<MessageResponse> {
        return try {
            menuRepository.save(updatedMenu.toEntity())
            ResponseEntity.ok(MessageResponse("Menu updated successfully", success = true))
        } catch (e: Exception) {
            ResponseEntity.ok(MessageResponse("Failed to update menu: ${e.message}"))
        }
    }
}