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
    val student: StudentEntity,

    // Monday
    var mon_bf: Boolean = false,
    var mon_ln: Boolean = false,
    var mon_dn: Boolean = false,

    // Tuesday
    var tue_bf: Boolean = false,
    var tue_ln: Boolean = false,
    var tue_dn: Boolean = false,

    // Wednesday
    var wed_bf: Boolean = false,
    var wed_ln: Boolean = false,
    var wed_dn: Boolean = false,

    // Thursday
    var thu_bf: Boolean = false,
    var thu_ln: Boolean = false,
    var thu_dn: Boolean = false,

    // Friday
    var fri_bf: Boolean = false,
    var fri_ln: Boolean = false,
    var fri_dn: Boolean = false,

    // Saturday
    var sat_bf: Boolean = false,
    var sat_ln: Boolean = false,
    var sat_dn: Boolean = false,

    // Sunday
    var sun_bf: Boolean = false,
    var sun_ln: Boolean = false,
    var sun_dn: Boolean = false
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
