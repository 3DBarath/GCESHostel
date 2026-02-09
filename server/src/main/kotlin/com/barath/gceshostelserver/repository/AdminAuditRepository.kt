package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.AdminAuditLog
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface AdminAuditRepository : JpaRepository<AdminAuditLog, Long>
