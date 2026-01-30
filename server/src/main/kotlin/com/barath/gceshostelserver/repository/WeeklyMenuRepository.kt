package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.MealTime
import com.barath.gceshostelserver.data.entity.WeeklyMenuEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface WeeklyMenuRepository : JpaRepository<WeeklyMenuEntity, MealTime>
