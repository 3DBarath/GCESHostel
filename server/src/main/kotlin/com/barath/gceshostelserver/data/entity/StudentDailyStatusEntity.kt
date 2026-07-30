package com.barath.gceshostelserver.data.entity

import jakarta.persistence.*
import org.springframework.data.domain.Persistable

@Entity
@Table(name = "student_daily_status")
class StudentDailyStatusEntity(
    @Id
    @Column(name = "student_id")
    private val id: String,

    @OneToOne(fetch = FetchType.LAZY)
    @MapsId
    @JoinColumn(name = "student_id")
    @com.fasterxml.jackson.annotation.JsonBackReference
    val student: StudentEntity,

    var next_day_bf: Boolean = false,
    var next_day_ln: Boolean = false,
    var next_day_dn: Boolean = false,

    @Column(name = "is_verified")
    var isVerified: Boolean = false,

    @Version
    var version: Long = 0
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
