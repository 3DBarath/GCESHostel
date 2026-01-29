package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.MenuTokenEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface TokenRepository : JpaRepository<MenuTokenEntity, String>
