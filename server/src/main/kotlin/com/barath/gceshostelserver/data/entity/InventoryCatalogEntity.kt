package com.barath.gceshostelserver.data.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table

@Entity
@Table(name = "inventory_catalog")
data class InventoryCatalogEntity(
    @Id
    val id: String = "GLOBAL",

    @Column(columnDefinition = "TEXT", nullable = false)
    var catalogJson: String = "{}"
)
