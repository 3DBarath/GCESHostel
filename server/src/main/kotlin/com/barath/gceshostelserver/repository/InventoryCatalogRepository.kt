package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.InventoryCatalogEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface InventoryCatalogRepository : JpaRepository<InventoryCatalogEntity, String>
