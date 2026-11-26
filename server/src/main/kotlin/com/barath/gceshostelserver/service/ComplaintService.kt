package com.barath.gceshostelserver.service

import com.barath.common.data.ComplaintType
import com.barath.common.dto.ComplaintActionResponse
import com.barath.common.dto.ComplaintDTO
import com.barath.common.dto.ComplaintPagedResponse
import com.barath.common.dto.CreateComplaintRequest
import com.barath.common.dto.UpdateComplaintStatusRequest
import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ResourceNotFoundException
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.event.ComplaintCreatedEvent
import com.barath.gceshostelserver.data.entity.ComplaintEntity
import com.barath.gceshostelserver.data.entity.StaffEntity
import com.barath.gceshostelserver.repository.ComplaintRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.getOrThrow
import com.barath.gceshostelserver.repository.getStudentOrThrow
import com.barath.gceshostelserver.sse.SseEmitterManager
import com.barath.gceshostelserver.util.AfterCommitExecutor
import org.slf4j.LoggerFactory
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

@Service
class ComplaintService(
    private val complaintRepository: ComplaintRepository,
    private val userRepository: UserRepository,
    private val fcmService: FCMService,
    private val eventPublisher: ApplicationEventPublisher,
    private val afterCommitExecutor: AfterCommitExecutor,
    private val sseEmitterManager: SseEmitterManager,
) {
    private val log = LoggerFactory.getLogger(ComplaintService::class.java)

    companion object {
        private val VALID_STATUSES = setOf("PENDING", "IN_PROGRESS", "RESOLVED", "REJECTED")
        private val PEER_VISIBLE_TYPES = listOf(ComplaintType.MISSING_ITEM, ComplaintType.FLOOR)
    }

    @Transactional
    fun createComplaint(studentId: String, request: CreateComplaintRequest): ComplaintActionResponse {
        val student = userRepository.getStudentOrThrow(studentId)

        if (request.description.isBlank()) {
            throw ValidationException("Complaint description cannot be empty")
        }

        val complaint = ComplaintEntity(
            type = request.type,
            description = request.description,
            location = request.location,
            student = student,
            status = "PENDING"
        )

        complaintRepository.save(complaint)

        // Publish event for async side-effects (FCM notifications, audit logging, etc.)
        eventPublisher.publishEvent(
            ComplaintCreatedEvent(
                studentId = student.id,
                studentName = student.name ?: student.id,
                studentYear = student.year,
                complaintType = request.type,
                complaintDescription = request.description
            )
        )

        return ComplaintActionResponse(true, "Complaint registered successfully")
    }

    @Transactional(readOnly = true)
    fun getStudentComplaints(studentId: String): List<ComplaintDTO> {
        val student = userRepository.getStudentOrThrow(studentId)
        val complaints = complaintRepository.findByStudentIdOrderByCreatedAtDesc(student.id)
        return complaints.map { it.toDTO() }
    }

    @Transactional(readOnly = true)
    fun getStudentComplaintsPaged(
        studentId: String,
        type: ComplaintType? = null,
        status: String? = null,
        page: Int,
        size: Int
    ): ComplaintPagedResponse {
        val student = userRepository.getStudentOrThrow(studentId)
        val effectiveType = type?.takeIf { it != ComplaintType.ALL && it != ComplaintType.NONE }
        val normalizedStatus = normalizeStatusFilter(status)
        val pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"))
        val pageResult = complaintRepository.findByStudentIdWithFiltersPaginated(
            student.id, effectiveType, normalizedStatus, pageable
        )
        val counts = toStatusCountMap(complaintRepository.countByStatusForStudent(student.id))
        return pageResult.toPagedResponse(counts)
    }

    @Transactional(readOnly = true)
    fun getPeerComplaintsPaged(
        studentId: String,
        type: ComplaintType? = null,
        status: String? = null,
        page: Int,
        size: Int
    ): ComplaintPagedResponse {
        val student = userRepository.getStudentOrThrow(studentId)
        val effectiveType = type?.takeIf { it != ComplaintType.ALL && it != ComplaintType.NONE }
        val queryTypes = if (effectiveType != null) {
            if (effectiveType !in PEER_VISIBLE_TYPES) {
                throw PermissionDeniedException("Students can only view peer Missing Item and Floor complaints")
            }
            listOf(effectiveType)
        } else {
            PEER_VISIBLE_TYPES
        }
        val normalizedStatus = normalizeStatusFilter(status)
        val pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"))
        val pageResult = complaintRepository.findPeerComplaintsPaginated(
            student.year, queryTypes, normalizedStatus, pageable
        )
        val counts = toStatusCountMap(complaintRepository.countByStatusForPeer(student.year, PEER_VISIBLE_TYPES))
        return pageResult.toPagedResponse(counts)
    }

    @Transactional(readOnly = true)
    fun getAllComplaints(staffId: String): List<ComplaintDTO> {
        val staff = userRepository.getOrThrow(staffId, "Staff")
        val role = staff.role ?: "NONE"
        if (!isStaffAuthorizedForComplaints(role)) {
             throw PermissionDeniedException("You do not have permission to view complaints pool")
        }

        val allComplaints = complaintRepository.findAllWithDetails()
        
        // Filter based on role
        val filteredComplaints = when {
            isElectricianRole(role) -> allComplaints.filter { it.type == ComplaintType.ELECTRIC }
            role.startsWith("STAFF_MAINTENANCE") || role.startsWith("STAFF_ADMIN") || role.startsWith("DEV_ADMIN") || role.startsWith("HEAD") -> allComplaints
            else -> emptyList()
        }

        return filteredComplaints.map { it.toDTO() }
    }

    @Transactional(readOnly = true)
    fun getAllComplaintsPaged(
        staffId: String,
        type: ComplaintType? = null,
        status: String? = null,
        page: Int,
        size: Int
    ): ComplaintPagedResponse {
        val staff = userRepository.getOrThrow(staffId, "Staff")
        val role = staff.role ?: "NONE"
        if (!isStaffAuthorizedForComplaints(role)) {
            throw PermissionDeniedException("You do not have permission to view complaints pool")
        }

        val effectiveType = if (isElectricianRole(role)) {
            ComplaintType.ELECTRIC
        } else {
            type?.takeIf { it != ComplaintType.ALL && it != ComplaintType.NONE }
        }
        val normalizedStatus = normalizeStatusFilter(status)
        val pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"))
        val pageResult = complaintRepository.findAllWithFiltersPaginated(effectiveType, normalizedStatus, pageable)
        val countScopeType = if (isElectricianRole(role)) ComplaintType.ELECTRIC else null
        val counts = toStatusCountMap(complaintRepository.countByStatusForAll(countScopeType))
        return pageResult.toPagedResponse(counts)
    }

    @Transactional
    fun updateComplaintStatus(staffId: String, request: UpdateComplaintStatusRequest): ComplaintActionResponse {
        val staff = userRepository.getStaffOrThrow(staffId)
        val staffRole = staff.role ?: "NONE"

        if (!isStaffAuthorizedForComplaints(staffRole)) {
            throw PermissionDeniedException("You do not have permission to manage complaints")
        }

        val complaint = complaintRepository.findByIdWithDetails(request.complaintId) 
            ?: throw ResourceNotFoundException("Complaint", request.complaintId.toString())

        // Ensure electrician can only update electric complaints
        if ((staffRole.startsWith("STAFF_ELECTRICIAN") || staffRole.startsWith("STAFF_ELECTRITION")) && complaint.type != ComplaintType.ELECTRIC) {
            throw PermissionDeniedException("You can only manage electrical complaints")
        }

        val oldStatus = complaint.status
        val newStatus = request.newStatus

        if (newStatus !in listOf("PENDING", "IN_PROGRESS", "RESOLVED", "REJECTED")) {
            throw ValidationException("Invalid status: $newStatus")
        }

        complaint.status = newStatus
        
        if (request.adminRemarks != null) {
            complaint.adminRemarks = request.adminRemarks
        }

        // Auto assign to the staff who transitions it to IN_PROGRESS or RESOLVED
        if (newStatus == "IN_PROGRESS" || newStatus == "RESOLVED" || newStatus == "REJECTED") {
             if (complaint.assignedStaff == null) {
                 complaint.assignedStaff = staff
             }
        }
        
        // Unassign if moved back to pending
        if (newStatus == "PENDING") {
            complaint.assignedStaff = null
        }

        if (newStatus == "RESOLVED" || newStatus == "REJECTED") {
            if (complaint.resolvedAt == null) {
                complaint.resolvedAt = LocalDateTime.now()
            }
        } else {
             complaint.resolvedAt = null // If reopened
        }

        complaintRepository.save(complaint)

        // Notify student after transaction commits (FCM network failure must not roll back DB)
        if (oldStatus != newStatus) {
            val studentToken = complaint.student.fcmToken
            if (!studentToken.isNullOrBlank()) {
                afterCommitExecutor.execute {
                    try {
                        fcmService.sendNotification(
                            targetUserId = complaint.student.id,
                            title = "Complaint Status Updated",
                            body = "Your ${complaint.type.name} complaint is now $newStatus"
                        )
                    } catch (e: Exception) {
                        log.warn("Failed to send complaint status notification: {}", e.message)
                    }
                }
            }
            broadcastComplaintUpdate(complaint.id, newStatus)
        }

        return ComplaintActionResponse(true, "Complaint status updated to $newStatus")
    }

    @Transactional
    fun resolveByStudent(studentId: String, complaintId: Long): ComplaintActionResponse {
        userRepository.getStudentOrThrow(studentId)
        val complaint = complaintRepository.findByIdWithDetails(complaintId)
            ?: throw ResourceNotFoundException("Complaint", complaintId.toString())

        if (complaint.student.id != studentId) {
            throw PermissionDeniedException("You can only resolve your own complaints")
        }
        if (complaint.status == "RESOLVED" || complaint.status == "REJECTED") {
            throw ValidationException("Complaint is already ${complaint.status.lowercase()}")
        }

        complaint.status = "RESOLVED"
        complaint.resolvedAt = LocalDateTime.now()
        complaintRepository.save(complaint)

        val assignedStaffId = complaint.assignedStaff?.id
        if (!assignedStaffId.isNullOrBlank()) {
            afterCommitExecutor.execute {
                try {
                    fcmService.sendNotification(
                        targetUserId = assignedStaffId,
                        title = "Complaint Marked Resolved",
                        body = "${complaint.student.name} confirmed their ${complaint.type.name} complaint is resolved."
                    )
                } catch (e: Exception) {
                    log.warn("Failed to send student resolution notification: {}", e.message)
                }
            }
        }
        broadcastComplaintUpdate(complaint.id, "RESOLVED")
        return ComplaintActionResponse(true, "Complaint marked as resolved")
    }

    @Transactional
    fun withdrawComplaint(studentId: String, complaintId: Long): ComplaintActionResponse {
        userRepository.getStudentOrThrow(studentId)
        val complaint = complaintRepository.findByIdWithDetails(complaintId)
            ?: throw ResourceNotFoundException("Complaint", complaintId.toString())

        if (complaint.student.id != studentId) {
            throw PermissionDeniedException("You can only withdraw your own complaints")
        }
        if (complaint.status != "PENDING") {
            throw ValidationException("Only pending complaints can be withdrawn")
        }

        complaintRepository.delete(complaint)
        broadcastComplaintUpdate(complaintId, "WITHDRAWN")
        return ComplaintActionResponse(true, "Complaint withdrawn successfully")
    }

    private fun broadcastComplaintUpdate(complaintId: Long, status: String) {
        afterCommitExecutor.execute {
            try {
                sseEmitterManager.broadcast(
                    "complaint",
                    """{"type":"STATUS_UPDATED","complaintId":$complaintId,"status":"$status"}"""
                )
            } catch (e: Exception) {
                log.warn("Failed to broadcast complaint SSE update: {}", e.message)
            }
        }
    }

    private fun normalizeStatusFilter(status: String?): String? {
        if (status.isNullOrBlank() || status == "ALL") return null
        if (status !in VALID_STATUSES) throw ValidationException("Invalid status: $status")
        return status
    }

    private fun toStatusCountMap(rows: List<Array<Any>>): Map<String, Long> =
        rows.associate { row -> row[0].toString() to (row[1] as Number).toLong() }

    private fun Page<ComplaintEntity>.toPagedResponse(statusCounts: Map<String, Long>): ComplaintPagedResponse {
        return ComplaintPagedResponse(
            complaints = this.content.map { it.toDTO() },
            page = this.number,
            size = this.size,
            totalItems = this.totalElements,
            totalPages = this.totalPages,
            hasNext = this.hasNext(),
            statusCounts = statusCounts
        )
    }

    private fun isElectricianRole(role: String): Boolean {
        return role.startsWith("STAFF_ELECTRICIAN") || role.startsWith("STAFF_ELECTRITION")
    }

    private fun isStaffAuthorizedForComplaints(role: String): Boolean {
        return role == "STAFF_MAINTENANCE" || role == "STAFF_ADMIN" || role == "DEV_ADMIN" || role == "HEAD" || isElectricianRole(role)
    }

    private fun ComplaintEntity.toDTO(): ComplaintDTO {
        return ComplaintDTO(
            id = this.id,
            type = this.type,
            description = this.description,
            location = this.location,
            status = this.status,
            senderId = this.student.id,
            senderName = this.student.name,
            senderYear = this.student.year,
            senderDept = this.student.dept,
            assignedStaffId = this.assignedStaff?.id,
            assignedStaffName = this.assignedStaff?.name,
            createdAt = this.createdAt.toString(),
            resolvedAt = this.resolvedAt?.toString(),
            adminRemarks = this.adminRemarks
        )
    }

    // Helper to get staff or throw
    private fun UserRepository.getStaffOrThrow(id: String): StaffEntity {
        val user = this.findById(id).orElseThrow { ResourceNotFoundException("Staff", id) }
        if (user !is StaffEntity) {
             throw ValidationException("User is not a staff member")
        }
        return user
    }
}
