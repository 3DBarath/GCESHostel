package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.SystemSettingsEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface SystemSettingsRepository : JpaRepository<SystemSettingsEntity, String>
