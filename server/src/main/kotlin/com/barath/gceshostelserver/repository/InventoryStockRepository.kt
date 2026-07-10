package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.InventoryStockEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.util.Optional

@Repository
interface InventoryStockRepository : JpaRepository<InventoryStockEntity, Long> {
    fun findByItemIdAndUnit(itemId: String, unit: String): Optional<InventoryStockEntity>
    fun findByCustomNameIgnoreCaseAndUnit(customName: String, unit: String): Optional<InventoryStockEntity>
}
