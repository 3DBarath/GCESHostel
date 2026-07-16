package com.barath.gceshostelserver.repository

import com.barath.common.dto.MealTime
import com.barath.gceshostelserver.data.entity.MenuTokenEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface MenuTokenRepository : JpaRepository<MenuTokenEntity, Long> {
    fun findByDayAndMealTime(day: String, mealTime: MealTime): List<MenuTokenEntity>

    fun findByDay(day: String): List<MenuTokenEntity>
    
    fun findByDayAndMealTimeAndTokenName(day: String, mealTime: MealTime, tokenName: String): MenuTokenEntity?
    
    fun deleteByDayAndMealTimeAndTokenNameNotIn(day: String, mealTime: MealTime, tokenNames: List<String>)
    
    fun deleteByDayAndMealTime(day: String, mealTime: MealTime)

    fun findByMealTime(mealTime: MealTime): List<MenuTokenEntity>
}
