package com.barath.common.dto

import com.barath.common.data.ComplaintType
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import kotlinx.serialization.Serializable

@Serializable
data class ComplaintDTO(
    val id: Long,
    val type: ComplaintType,
    val description: String,
    val location: String?, // Additional info like room number
    val status: String, // PENDING, IN_PROGRESS, RESOLVED, REJECTED
    val senderId: String,
    val senderName: String, // Handy for UI
    val senderYear: Int? = null,
    val senderDept: String? = null,
    val assignedStaffId: String?,
    val assignedStaffName: String?,
    val createdAt: String,
    val resolvedAt: String?,
    val adminRemarks: String?
)

@Serializable
data class CreateComplaintRequest(
    @field:NotNull(message = "Complaint type is required")
    val type: ComplaintType,
    @field:NotBlank(message = "Description cannot be empty")
    val description: String,
    val location: String? = null
)

@Serializable
data class UpdateComplaintStatusRequest(
    val complaintId: Long,
    @field:NotBlank(message = "Status is required")
    val newStatus: String, // PENDING, IN_PROGRESS, RESOLVED, REJECTED
    val adminRemarks: String? = null
)

@Serializable
data class ComplaintListResponse(
    val complaints: List<ComplaintDTO>
)

@Serializable
data class ComplaintActionResponse(
    val success: Boolean,
    val message: String
)

@Serializable
data class ComplaintPagedResponse(
    val complaints: List<ComplaintDTO>,
    val page: Int,
    val size: Int,
    val totalItems: Long,
    val totalPages: Int,
    val hasNext: Boolean,
    val statusCounts: Map<String, Long> = emptyMap()
)
