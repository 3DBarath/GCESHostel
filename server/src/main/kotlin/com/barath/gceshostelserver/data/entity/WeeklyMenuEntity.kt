package com.barath.gceshostelserver.data.entity

import com.barath.common.dto.MealTime
import jakarta.persistence.*

@Entity
@Table(name = "weekly_menus")
class WeeklyMenuEntity(
    @Id
    @Column(name = "meal_time")
    @Enumerated(EnumType.STRING)
    val mealTime: MealTime = MealTime.BREAKFAST,

    @Column(columnDefinition = "TEXT")
    var monday: String = "",

    @Column(columnDefinition = "TEXT")
    var tuesday: String = "",

    @Column(columnDefinition = "TEXT")
    var wednesday: String = "",

    @Column(columnDefinition = "TEXT")
    var thursday: String = "",

    @Column(columnDefinition = "TEXT")
    var friday: String = "",

    @Column(columnDefinition = "TEXT")
    var saturday: String = "",

    @Column(columnDefinition = "TEXT")
    var sunday: String = ""
)
