package com.barath.gceshostelserver.data.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.LocalDate
import java.time.OffsetDateTime

@Entity
@Table(name = "mess_wastage")
class MessWastageEntity(
    @Id
    val date: LocalDate,

    @Column(name = "bf_type")
    var bfType: String = "NONE",

    @Column(name = "bf_qty")
    var bfQty: Int = 0,

    @Column(name = "ln_type")
    var lnType: String = "NONE",

    @Column(name = "ln_qty")
    var lnQty: Int = 0,

    @Column(name = "dn_type")
    var dnType: String = "NONE",

    @Column(name = "dn_qty")
    var dnQty: Int = 0,

    @Column(name = "updated_by")
    var updatedBy: String? = null,

    @Column(name = "updated_at")
    var updatedAt: OffsetDateTime = OffsetDateTime.now()
)
