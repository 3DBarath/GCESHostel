package com.barath.gceshostelserver.data.entity

import jakarta.persistence.*
import java.time.LocalDateTime
import java.util.Objects

@Entity
@Table(name = "inventory_stocks")
class InventoryStockEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,

    @Column(name = "item_id", length = 30, nullable = true)
    var itemId: String? = null,

    @Column(name = "custom_name", length = 100, nullable = true)
    var customName: String? = null,

    @Column(nullable = false)
    var quantity: Double,

    @Column(length = 10, nullable = false)
    var unit: String,

    @Column(nullable = false)
    var price: Double,

    @Column(name = "total_value", nullable = false)
    var totalValue: Double,

    @Column(name = "updated_at", nullable = false)
    var updatedAt: LocalDateTime = LocalDateTime.now()
) {
    // Helper to sync total value based on quantity and price
    fun calculateTotalValue() {
        this.totalValue = Math.round(this.quantity * this.price * 100.0) / 100.0
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is InventoryStockEntity) return false
        return id != 0L && id == other.id
    }

    override fun hashCode(): Int = Objects.hash(id)
}
