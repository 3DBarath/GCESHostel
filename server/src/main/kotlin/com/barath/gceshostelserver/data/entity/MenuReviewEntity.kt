package com.barath.gceshostelserver.data.entity

import com.barath.common.dto.MealTime
import jakarta.persistence.*
import java.time.LocalDate

@Entity
@Table(
    name = "menu_reviews",
    uniqueConstraints = [
        UniqueConstraint(columnNames = ["student_id", "review_date", "meal_time"])
    ]
)
class MenuReviewEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,

    @Column(name = "student_id", nullable = false)
    val studentId: String,

    @Column(name = "meal_time", nullable = false)
    @Enumerated(EnumType.STRING)
    val mealTime: MealTime,

    @Column(name = "review_date", nullable = false)
    val reviewDate: LocalDate,

    @Column(nullable = false)
    val rating: Int,

    @Column(columnDefinition = "TEXT")
    val comment: String? = null
)
