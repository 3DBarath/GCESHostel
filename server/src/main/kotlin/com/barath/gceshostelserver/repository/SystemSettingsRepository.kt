package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.SystemSettingsEntity
import org.springframework.cache.annotation.CacheEvict
import org.springframework.cache.annotation.Cacheable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.util.*

@Repository
interface SystemSettingsRepository : JpaRepository<SystemSettingsEntity, String> {

    @Cacheable("systemSettings")
    override fun findById(id: String): Optional<SystemSettingsEntity>

    @CacheEvict(value = ["systemSettings"], key = "#entity.id")
    override fun <S : SystemSettingsEntity> save(entity: S): S

    @CacheEvict(value = ["systemSettings"], key = "#id")
    override fun deleteById(id: String)

    @CacheEvict(value = ["systemSettings"], key = "#entity.id")
    override fun delete(entity: SystemSettingsEntity)
}
