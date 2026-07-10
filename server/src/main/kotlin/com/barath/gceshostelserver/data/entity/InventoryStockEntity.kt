package com.barath.gceshostelserver.data.entity

import jakarta.persistence.*
import java.time.LocalDateTime

@Entity
@Table(name = "inventory_stocks")
data class InventoryStockEntity(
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
        this.totalValue = this.quantity * this.price
    }
}
