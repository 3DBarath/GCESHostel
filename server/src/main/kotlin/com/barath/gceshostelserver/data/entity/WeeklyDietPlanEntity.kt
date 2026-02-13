package com.barath.gceshostelserver.data.entity

import jakarta.persistence.*

import org.springframework.data.domain.Persistable

@Entity
@Table(name = "weekly_diet_plans")
class WeeklyDietPlanEntity(
    @Id
    @Column(name = "student_id")
    private val id: String,

    @OneToOne
    @MapsId
    @JoinColumn(name = "student_id")
    @com.fasterxml.jackson.annotation.JsonBackReference
    val student: StudentEntity,

    // Stored as JSONB in PostgreSQL
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name = "meal_preferences", columnDefinition = "jsonb")
    var mealPreferences: com.barath.gceshostelserver.data.entity.json.WeeklyDietPlanJson = com.barath.gceshostelserver.data.entity.json.WeeklyDietPlanJson()
) : Persistable<String> {

    @Transient
    private var isNew = true

    override fun getId(): String = id

    override fun isNew(): Boolean = isNew

    @PostLoad
    @PostPersist
    fun markNotNew() {
        isNew = false
    }
}
