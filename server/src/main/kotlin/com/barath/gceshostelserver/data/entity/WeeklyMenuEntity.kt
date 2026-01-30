package com.barath.gceshostelserver.data.entity

import jakarta.persistence.*

@Entity
@Table(name = "weekly_menus")
class WeeklyMenuEntity(
    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "meal_time")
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

enum class MealTime {
    BREAKFAST,
    LUNCH,
    DINNER
}
