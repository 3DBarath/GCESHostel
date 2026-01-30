package com.barath.gceshostelserver.data.entity

import jakarta.persistence.*

@Entity
@Table(name = "weekly_menus_v2")
class WeeklyMenuEntity(
    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "meal_time")
    val mealTime: MealTime = MealTime.BREAKFAST,

    @Lob
    @Column(columnDefinition = "TEXT")
    var monday: String = "",

    @Lob
    @Column(columnDefinition = "TEXT")
    var tuesday: String = "",

    @Lob
    @Column(columnDefinition = "TEXT")
    var wednesday: String = "",

    @Lob
    @Column(columnDefinition = "TEXT")
    var thursday: String = "",

    @Lob
    @Column(columnDefinition = "TEXT")
    var friday: String = "",

    @Lob
    @Column(columnDefinition = "TEXT")
    var saturday: String = "",

    @Lob
    @Column(columnDefinition = "TEXT")
    var sunday: String = ""
)

enum class MealTime {
    BREAKFAST,
    LUNCH,
    DINNER
}
