package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.WeeklyDietPlanEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface WeeklyDietPlanRepository : JpaRepository<WeeklyDietPlanEntity, String>
