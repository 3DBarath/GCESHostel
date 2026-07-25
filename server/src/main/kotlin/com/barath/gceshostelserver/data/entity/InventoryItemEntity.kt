package com.barath.gceshostelserver.data.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.util.Objects

@Entity
@Table(name = "inventory_items")
class InventoryItemEntity(
    @Id
    @Column(length = 30)
    var id: String,

    @Column(name = "category_key", length = 30, nullable = false)
    var categoryKey: String,

    @Column(name = "name_ta", length = 100, nullable = false)
    var nameTa: String,

    @Column(name = "name_en", length = 100, nullable = false)
    var nameEn: String,

    @Column(name = "default_unit", length = 10, nullable = false)
    var defaultUnit: String
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is InventoryItemEntity) return false
        return id == other.id
    }

    override fun hashCode(): Int = Objects.hash(id)
}
