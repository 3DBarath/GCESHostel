package com.barath.gceshostelserver.repository

import com.barath.common.dto.MealTime
import com.barath.gceshostelserver.data.entity.MenuTokenEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

@Repository
interface MenuTokenRepository : JpaRepository<MenuTokenEntity, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM MenuTokenEntity t WHERE t.id = :id")
    fun findByIdForUpdate(@Param("id") id: Long): java.util.Optional<MenuTokenEntity>

    fun findByDayAndMealTime(day: String, mealTime: MealTime): List<MenuTokenEntity>

    fun findByDay(day: String): List<MenuTokenEntity>
    
    fun findByDayAndMealTimeAndTokenName(day: String, mealTime: MealTime, tokenName: String): MenuTokenEntity?
    
    fun deleteByDayAndMealTimeAndTokenNameNotIn(day: String, mealTime: MealTime, tokenNames: List<String>)
    
    fun deleteByDayAndMealTime(day: String, mealTime: MealTime)

    fun findByMealTime(mealTime: MealTime): List<MenuTokenEntity>
}
