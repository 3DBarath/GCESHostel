package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.StaffAppRoleEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface StaffAppRoleRepository : JpaRepository<StaffAppRoleEntity, String> {
    fun findByUserId(userId: String): List<StaffAppRoleEntity>
    fun findByRevokedAtIsNull(): List<StaffAppRoleEntity>
    fun findByUserIdAndRevokedAtIsNull(userId: String): List<StaffAppRoleEntity>
}
