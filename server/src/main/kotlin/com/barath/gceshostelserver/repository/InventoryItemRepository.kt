package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.InventoryItemEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface InventoryItemRepository : JpaRepository<InventoryItemEntity, String>
