package com.barath.gceshostelserver.service

import com.barath.common.dto.MenuRequest
import com.barath.common.dto.MenuResponse
import com.barath.gceshostelserver.data.entity.MenuEntity
import com.barath.gceshostelserver.repository.MenuRepository
import org.springframework.stereotype.Service
import java.time.LocalDate

@Service
class MenuService(private val menuRepository: MenuRepository) {

    fun createOrUpdateMenu(request: MenuRequest): MenuResponse {
        val date = LocalDate.parse(request.date)
        val existingMenu = menuRepository.findByDateAndMealType(date, request.mealType)

        val menuToSave = existingMenu.map {
            it.copy(items = request.items, specialItems = request.specialItems)
        }.orElseGet {
            MenuEntity(
                date = date,
                mealType = request.mealType,
                items = request.items,
                specialItems = request.specialItems
            )
        }

        val saved = menuRepository.save(menuToSave)
        return mapToResponse(saved)
    }

    fun getMenuForDate(date: LocalDate): List<MenuResponse> {
        return menuRepository.findByDate(date).map { mapToResponse(it) }
    }

    private fun mapToResponse(entity: MenuEntity): MenuResponse {
        return MenuResponse(
            id = entity.id ?: "",
            date = entity.date.toString(),
            mealType = entity.mealType,
            items = entity.items,
            specialItems = entity.specialItems
        )
    }
}
