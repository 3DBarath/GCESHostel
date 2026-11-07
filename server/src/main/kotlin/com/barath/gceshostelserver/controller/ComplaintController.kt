package com.barath.gceshostelserver.controller

import com.barath.common.data.ComplaintType
import com.barath.common.dto.ComplaintActionResponse
import com.barath.common.dto.ComplaintDTO
import com.barath.common.dto.ComplaintListResponse
import com.barath.common.dto.ComplaintPagedResponse
import com.barath.common.dto.CreateComplaintRequest
import com.barath.common.dto.UpdateComplaintStatusRequest
import com.barath.gceshostelserver.monitoring.Timed
import com.barath.gceshostelserver.security.CurrentUserId
import com.barath.gceshostelserver.service.ComplaintService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import jakarta.validation.Valid

@RestController
@RequestMapping("/api/complaints")
class ComplaintController(
    private val complaintService: ComplaintService
) {

    // --- Student Endpoints ---

    @PostMapping("/student/create")
    fun createComplaint(
        @CurrentUserId studentId: String,
        @Valid @RequestBody request: CreateComplaintRequest
    ): ResponseEntity<ComplaintActionResponse> {
        return ResponseEntity.ok(complaintService.createComplaint(studentId, request))
    }

    @GetMapping("/student/my-complaints")
    fun getMyComplaints(
        @CurrentUserId studentId: String,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ): ResponseEntity<ComplaintPagedResponse> {
        val result = complaintService.getStudentComplaintsPaged(studentId, page, size.coerceIn(1, 100))
        return ResponseEntity.ok(result)
    }

    // --- Staff Endpoints ---

    @Timed
    @GetMapping("/admin/all")
    fun getAllComplaints(
        @CurrentUserId staffId: String,
        @RequestParam(required = false) type: ComplaintType?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ): ResponseEntity<ComplaintPagedResponse> {
        val result = complaintService.getAllComplaintsPaged(staffId, type, page, size.coerceIn(1, 100))
        return ResponseEntity.ok(result)
    }

    @PutMapping("/admin/update-status")
    fun updateComplaintStatus(
        @CurrentUserId staffId: String,
        @Valid @RequestBody request: UpdateComplaintStatusRequest
    ): ResponseEntity<ComplaintActionResponse> {
        return ResponseEntity.ok(complaintService.updateComplaintStatus(staffId, request))
    }
}
