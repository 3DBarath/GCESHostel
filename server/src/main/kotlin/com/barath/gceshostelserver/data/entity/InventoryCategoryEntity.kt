package com.barath.gceshostelserver.data.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table

@Entity
@Table(name = "inventory_categories")
data class InventoryCategoryEntity(
    @Id
    @Column(name = "category_key", length = 30)
    var categoryKey: String,

    @Column(name = "name_ta", length = 100, nullable = false)
    var nameTa: String,

    @Column(name = "name_en", length = 100, nullable = false)
    var nameEn: String
)
