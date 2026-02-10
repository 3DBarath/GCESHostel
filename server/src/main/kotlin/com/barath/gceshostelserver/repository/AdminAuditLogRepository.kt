package com.barath.gceshostelserver.repository

import com.barath.gceshostelserver.data.entity.AdminAuditLog
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface AdminAuditLogRepository : JpaRepository<AdminAuditLog, Long> {
    fun findByTargetIdAndAcknowledgedFalseOrderByTimestampDesc(targetId: String): List<AdminAuditLog>
    fun findByTargetIdOrderByTimestampDesc(targetId: String): List<AdminAuditLog>
}
