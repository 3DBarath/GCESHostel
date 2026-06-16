package com.barath.gceshostelserver.service

import com.barath.common.data.ComplaintType
import com.barath.common.dto.ComplaintActionResponse
import com.barath.common.dto.ComplaintDTO
import com.barath.common.dto.CreateComplaintRequest
import com.barath.common.dto.UpdateComplaintStatusRequest
import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ResourceNotFoundException
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.data.entity.ComplaintEntity
import com.barath.gceshostelserver.data.entity.StaffEntity
import com.barath.gceshostelserver.repository.ComplaintRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.getOrThrow
import com.barath.gceshostelserver.repository.getStudentOrThrow
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

@Service
class ComplaintService(
    private val complaintRepository: ComplaintRepository,
    private val userRepository: UserRepository,
    private val fcmService: FCMService,
) {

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

        // --- Notification Logic ---
        val tokens = when (request.type) {
            ComplaintType.MISSING_ITEM, ComplaintType.FLOOR -> {
                // Notify all students in the same year
                userRepository.findFcmTokensByCriteria(dept = null, year = student.year, gender = null)
            }
            ComplaintType.ELECTRIC -> {
                // Notify only Electricians
                userRepository.findStaffByRolePrefixes(listOf("STAFF_ELECTRITION")).mapNotNull { it.fcmToken }
            }
            else -> {
                // Standard maintenance/admin notification
                userRepository.findStaffByRolePrefixes(listOf("STAFF_ADMIN", "STAFF_MAINTENANCE", "DEV_ADMIN", "HEAD"))
                    .mapNotNull { it.fcmToken }
            }
        }.filter { it.isNotBlank() }.distinct()
        
        if (tokens.isNotEmpty()) {
            try {
                val title = if (request.type == ComplaintType.MISSING_ITEM) "Missing Item Reported" else "New Complaint Raised"
                val body = if (request.type == ComplaintType.MISSING_ITEM) 
                    "A missing item has been reported in your year by ${student.name}."
                    else "${student.name} raised a new ${request.type.name} complaint."

                fcmService.sendMulticastNotification(
                    tokens = tokens,
                    title = title,
                    body = body,
                    data = mapOf("action" to "NEW_COMPLAINT", "type" to request.type.name)
                )
            } catch (e: Exception) {
                // Ignore fcm errors
            }
        }

        return ComplaintActionResponse(true, "Complaint registered successfully")
    }

    @Transactional(readOnly = true)
    fun getStudentComplaints(studentId: String): List<ComplaintDTO> {
        val student = userRepository.getStudentOrThrow(studentId)
        val complaints = complaintRepository.findByStudentIdOrderByCreatedAtDesc(student.id)
        return complaints.map { it.toDTO() }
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
            role.startsWith("STAFF_ELECTRITION") -> allComplaints.filter { it.type == ComplaintType.ELECTRIC }
            role.startsWith("STAFF_MAINTENANCE") || role.startsWith("STAFF_ADMIN") || role.startsWith("DEV_ADMIN") || role.startsWith("HEAD") -> allComplaints
            else -> emptyList()
        }

        return filteredComplaints.map { it.toDTO() }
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
        if (staffRole.startsWith("STAFF_ELECTRITION") && complaint.type != ComplaintType.ELECTRIC) {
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

        // Notify student if status changed
        if (oldStatus != newStatus) {
            val studentToken = complaint.student.fcmToken
            if (!studentToken.isNullOrBlank()) {
                 try {
                     fcmService.sendNotification(
                         targetUserId = complaint.student.id,
                         title = "Complaint Status Updated",
                         body = "Your ${complaint.type.name} complaint is now $newStatus"
                     )
                 } catch (e: Exception) {
                     // ignore
                 }
            }
        }

        return ComplaintActionResponse(true, "Complaint status updated to $newStatus")
    }

    private fun isStaffAuthorizedForComplaints(role: String): Boolean {
        return role == "STAFF_MAINTENANCE" || role == "STAFF_ADMIN" || role == "DEV_ADMIN" || role == "HEAD" || role == "STAFF_ELECTRITION"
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
    
    // Helper to get find by role prefixes
    private fun UserRepository.findStaffByRolePrefixes(prefixes: List<String>): List<StaffEntity> {
         // simplified fetch 
         val allStaff = this.findManagedStaffDTOs().mapNotNull { this.findById(it.id).orElse(null) as? StaffEntity }
         return allStaff.filter { s -> prefixes.any { p -> s.role?.startsWith(p) == true } }
    }
}
