package com.barath.gceshostelserver.data.entity

import jakarta.persistence.*
import java.time.LocalDate

@Entity
@Table(name = "student_token_history")
class StudentTokenHistoryEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(name = "student_id", nullable = false)
    val studentId: String,

    @Column(name = "date", nullable = false)
    val date: LocalDate,

    @Column(name = "meal_time", nullable = false)
    val mealTime: String,

    @Column(name = "token_id", nullable = false)
    val tokenId: Long,

    @Column(name = "token_name", nullable = false)
    val tokenName: String
)
