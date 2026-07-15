package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.AnnouncementEntity
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository

@Repository
interface AnnouncementRepository : JpaRepository<AnnouncementEntity, Long> {

    @Query("""
        SELECT a FROM AnnouncementEntity a
        WHERE a.level = 'ALL'
           OR (a.level = 'FULL'
               AND (:dept IS NULL OR a.targetDept IS NULL OR a.targetDept = :dept)
               AND (:year IS NULL OR a.targetYear IS NULL OR a.targetYear = :year)
               AND (:gender IS NULL OR a.targetGender IS NULL OR a.targetGender = :gender))
           OR a.userId = :userId
        ORDER BY a.timestamp DESC
    """)
    fun findFilteredAnnouncements(
        @Param("userId") userId: String,
        @Param("dept") dept: String?,
        @Param("year") year: String?,
        @Param("gender") gender: String?,
        pageable: Pageable
    ): Page<AnnouncementEntity>
}
