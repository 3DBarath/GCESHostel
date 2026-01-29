package com.barath.gceshostelserver.repository

import com.barath.common.dto.MealType
import com.barath.gceshostelserver.data.entity.MenuEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.time.LocalDate
import java.util.*

@Repository
interface MenuRepository : JpaRepository<MenuEntity, String> {
    fun findByDateAndMealType(date: LocalDate, mealType: MealType): Optional<MenuEntity>
    fun findByDateBetween(startDate: LocalDate, endDate: LocalDate): List<MenuEntity>
    fun findByDate(date: LocalDate): List<MenuEntity>
}