package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.InventoryCategoryEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface InventoryCategoryRepository : JpaRepository<InventoryCategoryEntity, String>
