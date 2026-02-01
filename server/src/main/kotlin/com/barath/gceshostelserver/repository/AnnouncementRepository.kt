package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.AnnouncementEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface AnnouncementRepository : JpaRepository<AnnouncementEntity, Long>
