package com.barath.gceshostelserver.service

import com.barath.common.data.AdminLevel
import com.barath.common.data.StaffRole
import com.barath.common.dto.AdminLogEntryDTO
import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ResourceNotFoundException
import com.barath.gceshostelserver.repository.AdminAuditLogRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.getOrThrow
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class AuditLogService(
    private val userRepository: UserRepository,
    private val auditLogRepository: AdminAuditLogRepository
) {

    @Transactional(readOnly = true)
    fun getAdminLogs(studentId: String): List<AdminLogEntryDTO> {
        val logs = auditLogRepository.findByTargetIdAndAcknowledgedFalseOrderByTimestampDesc(studentId)

        val actorIds = logs.map { it.actorId }.distinct()
        val actorsById = if (actorIds.isNotEmpty()) {
            userRepository.findAllById(actorIds).associateBy { it.id }
        } else {
            emptyMap()
        }

        return logs.map { log ->
            val actor = actorsById[log.actorId]
            val actorName = actor?.name ?: log.actorId
            val rawRole = actor?.role ?: "Admin"
            val actorRole = try {
                val lvl = AdminLevel.fromString(rawRole)
                if (lvl != AdminLevel.NONE) lvl.displayName else rawRole
            } catch (e: Exception) {
                try {
                    StaffRole.valueOf(rawRole).displayName
                } catch (e2: Exception) {
                    rawRole
                }
            }
            val actionDesc = when (log.actionType) {
                "ATTENDANCE_EDIT" -> "Attendance status modified from '${log.previousValue}' to '${log.newValue}'"
                "WEEKLY_PLAN_EDIT" -> "Weekly meal plan modified from '${log.previousValue}' to '${log.newValue}'"
                "NEXT_DAY_MEALS_EDIT" -> "Tomorrow's meal plan modified from '${log.previousValue}' to '${log.newValue}'"
                else -> "${log.actionType} modified from '${log.previousValue}' to '${log.newValue}'"
            }
            AdminLogEntryDTO(
                id = log.id,
                message = "$actionDesc by $actorName ($actorRole)",
                timestamp = log.timestamp.toString(),
                canClear = true
            )
        }
    }

    @Transactional(readOnly = true)
    fun getStudentAuditLogs(studentId: String): List<AdminLogEntryDTO> {
        return getAdminLogs(studentId)
    }

    @Transactional
    fun clearAdminLog(logId: Long, studentId: String): String {
        val log = auditLogRepository.findById(logId).orElseThrow {
            ResourceNotFoundException("Log Entry", logId.toString())
        }

        if (log.targetId != studentId) {
            throw PermissionDeniedException("Cannot clear log entry for another user")
        }

        log.acknowledged = true
        auditLogRepository.save(log)

        return "Log entry cleared"
    }
}
