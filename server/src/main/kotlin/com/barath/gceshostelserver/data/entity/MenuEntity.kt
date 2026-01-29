package com.barath.gceshostelserver.data.entity

import com.barath.common.dto.MealType
import jakarta.persistence.*
import java.time.LocalDate

@Entity
@Table(name = "menus", uniqueConstraints = [UniqueConstraint(columnNames = ["date", "meal_type"])])
data class MenuEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    val id: String? = null,

    @Column(nullable = false)
    val date: LocalDate,

    @Enumerated(EnumType.STRING)
    @Column(name = "meal_type", nullable = false)
    val mealType: MealType,

    @ElementCollection(fetch = FetchType.EAGER)
    val items: List<String> = emptyList(),

    @ElementCollection(fetch = FetchType.EAGER)
    val specialItems: List<String> = emptyList()
)
