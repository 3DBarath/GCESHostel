package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.entity.RefreshTokenEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository
import java.time.LocalDateTime

@Repository
interface RefreshTokenRepository : JpaRepository<RefreshTokenEntity, Long> {
    
    fun findByToken(token: String): RefreshTokenEntity?
    
    @Modifying
    @Query("DELETE FROM RefreshTokenEntity r WHERE r.userId = :userId")
    fun deleteByUserId(userId: String)
    
    @Modifying
    @Query("DELETE FROM RefreshTokenEntity r WHERE r.expiresAt < :date")
    fun deleteByExpiresAtBefore(date: LocalDateTime)
    
    @Modifying
    @Query("UPDATE RefreshTokenEntity r SET r.isRevoked = true, r.revokedAt = CURRENT_TIMESTAMP WHERE r.token = :token")
    fun revokeToken(token: String)
}
