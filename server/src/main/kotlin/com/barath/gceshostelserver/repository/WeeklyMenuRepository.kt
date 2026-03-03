package com.barath.gceshostelserver.repository

import com.barath.common.dto.MealTime
import com.barath.gceshostelserver.data.entity.WeeklyMenuEntity
import org.springframework.cache.annotation.CacheEvict
import org.springframework.cache.annotation.Cacheable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.util.*

@Repository
interface WeeklyMenuRepository : JpaRepository<WeeklyMenuEntity, MealTime> {

    @Cacheable("weeklyMenus")
    override fun findAll(): List<WeeklyMenuEntity>

    @Cacheable("weeklyMenusById")
    override fun findById(id: MealTime): Optional<WeeklyMenuEntity>

    @CacheEvict(value = ["weeklyMenus", "weeklyMenusById"], allEntries = true)
    override fun <S : WeeklyMenuEntity> save(entity: S): S
    
    @CacheEvict(value = ["weeklyMenus", "weeklyMenusById"], allEntries = true)
    override fun <S : WeeklyMenuEntity> saveAll(entities: Iterable<S>): List<S>

    @CacheEvict(value = ["weeklyMenus", "weeklyMenusById"], allEntries = true)
    override fun deleteById(id: MealTime)

    @CacheEvict(value = ["weeklyMenus", "weeklyMenusById"], allEntries = true)
    override fun delete(entity: WeeklyMenuEntity)

    @CacheEvict(value = ["weeklyMenus", "weeklyMenusById"], allEntries = true)
    override fun deleteAll()
}
