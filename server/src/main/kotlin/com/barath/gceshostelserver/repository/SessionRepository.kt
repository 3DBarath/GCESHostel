package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.SessionEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository

@Repository
interface SessionRepository : JpaRepository<SessionEntity, String> {

    @org.springframework.cache.annotation.Cacheable("sessions", key = "#id")
    override fun findById(id: String): java.util.Optional<SessionEntity>

    fun findByUserIdAndIsActive(userId: String, isActive: Boolean): List<SessionEntity>

    @Modifying
    @org.springframework.cache.annotation.CacheEvict("sessions", allEntries = true)
    @Query("UPDATE SessionEntity s SET s.isActive = false WHERE s.userId = :userId AND s.isActive = true")
    fun invalidateAllUserSessions(@Param("userId") userId: String)

    @Modifying
    @org.springframework.cache.annotation.CacheEvict("sessions", allEntries = true)
    @Query("UPDATE SessionEntity s SET s.isActive = false WHERE s.userId = :userId AND s.deviceId != :deviceId AND s.isActive = true")
    fun invalidateOtherDeviceSessions(@Param("userId") userId: String, @Param("deviceId") deviceId: String)

    @Modifying
    @org.springframework.cache.annotation.CacheEvict("sessions", allEntries = true)
    @Query("UPDATE SessionEntity s SET s.isActive = false WHERE s.sessionId = :sessionId")
    fun invalidateSession(@Param("sessionId") sessionId: String)
}
