package com.barath.gceshostelserver.controller

import com.barath.common.dto.AddSkeletonUserRequest
import com.barath.common.dto.ApiResponse
import com.barath.common.dto.CompleteProfileRequest
import com.barath.common.dto.ManagedStudentsResponse
import com.barath.gceshostelserver.service.AdminService
import com.barath.gceshostelserver.service.UserDisableService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

/**
 * Controller for admin/class representative user management operations.
 * Accessible by HEAD_DEPT, HEAD_HOSTEL, and MR admin levels.
 */
@RestController
@RequestMapping("/api/admin/manage")
class AdminController(
    private val adminService: AdminService,
    private val jwtUtils: com.barath.gceshostelserver.security.JwtUtils,
    private val userDisableService: UserDisableService
) {

    private fun getUserIdFromHeader(authHeader: String): String {
        val token = authHeader.replace("Bearer ", "")
        if (!jwtUtils.validateToken(token)) throw com.barath.common.exception.PermissionDeniedException("Invalid Token")
        return jwtUtils.getUserIdFromToken(token)
    }

    /**
     * Get all students managed by a HEAD (same year, dept, gender).
     * Only shows regular students (admin_level = NONE).
     *
     * @param userId The ID of the HEAD user
     * @return List of managed students with class info
     */
    /**
     * Get all students managed by a HEAD (same year, dept, gender).
     * Only shows regular students (admin_level = NONE).
     *
     * @param userId The ID of the HEAD user
     * @return List of managed students with class info
     */
    @GetMapping("/students")
    fun getMyStudents(
        @RequestHeader("Authorization") authHeader: String,
        @RequestParam(required = false) scope: String?,
        @RequestParam(required = false) filterDept: String?,
        @RequestParam(required = false) filterYear: Int?
    ): ResponseEntity<ApiResponse<ManagedStudentsResponse>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val response = adminService.getStudentsForHead(requesterId, scope, filterDept, filterYear)
        return ResponseEntity.ok(ApiResponse(success = true, data = response))
    }

    /**
     * Add a skeleton student with profile inherited from HEAD.
     */
    /**
     * Add a skeleton student with profile inherited from HEAD.
     */
    @PostMapping("/add")
    fun addSkeletonUser(
        @RequestHeader("Authorization") authHeader: String,
        @RequestBody request: AddSkeletonUserRequest
    ): ResponseEntity<ApiResponse<String>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val message = adminService.addSkeletonStudent(requesterId, request.regno)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    /**
     * Add a single student with full details.
     */
    @PostMapping("/add-single")
    fun addSingleStudent(
        @RequestHeader("Authorization") authHeader: String,
        @RequestBody request: com.barath.common.dto.AddSingleStudentRequest
    ): ResponseEntity<ApiResponse<String>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val message = adminService.addSingleStudent(
            headId = requesterId,
            regno = request.regno,
            name = request.name,
            dept = request.dept,
            year = request.year,
            gender = request.gender
        )
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    /**
     * Bulk add students in a range.
     */
    @PostMapping("/add-bundle")
    fun addBundleUser(
        @RequestHeader("Authorization") authHeader: String,
        @RequestBody request: com.barath.common.dto.BundleAddRequest
    ): ResponseEntity<ApiResponse<String>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val message = adminService.addBundleStudents(
            headId = requesterId,
            startRegNo = request.startRegNo,
            endRegNo = request.endRegNo,
            dept = request.dept,
            year = request.year,
            gender = request.gender
        )
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    /**
     * Remove a student from the system.
     * Security: Only allows deletion if student belongs to HEAD's class.
     * Cannot delete users with admin privileges.
     *
     * @param headUserId The ID of the HEAD user performing the deletion
     * @param regno The registration number of the student to remove
     * @return Success message
     */
    @DeleteMapping("/remove/{regno}")
    fun removeStudent(
        @RequestHeader("Authorization") authHeader: String,
        @PathVariable regno: String
    ): ResponseEntity<ApiResponse<String>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val message = adminService.removeStudent(requesterId, regno)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    /**
     * Complete user profile on first login.
     * Updates the placeholder name with actual user name and sets isProfileComplete = true.
     *
     * @param request Profile completion request with userId and name
     * @return Success message
     */
    @PostMapping("/complete-profile")
    fun completeProfile(@RequestBody request: CompleteProfileRequest): ResponseEntity<ApiResponse<String>> {
        val message = adminService.completeUserProfile(request.userId, request.name)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    /**
     * Check if a user's profile needs completion (for first login check).
     *
     * @param userId The user ID to check
     * @return isProfileComplete status
     */
    @GetMapping("/profile-status/{userId}")
    fun getProfileStatus(@PathVariable userId: String): ResponseEntity<ApiResponse<Boolean>> {
        // This could be optimized with a dedicated service method if needed
        val response = adminService.getStudentsForHead(userId)
        val student = response.students.find { it.id == userId }
        val isComplete = student?.isProfileComplete ?: true

        return ResponseEntity.ok(ApiResponse(success = true, data = isComplete))
    }

    /**
     * Promote students to next academic year.
     * SECURITY: Only HEAD can use this endpoint.
     *
     * @param request PromoteYearRequest with headId, fromYear, toYear, optional dept
     * @return Success message with count of promoted students
     */
    @PutMapping("/students/promote-year")
    fun promoteYear(
        @RequestHeader("Authorization") authHeader: String,
        @RequestBody request: com.barath.common.dto.PromoteYearRequest
    ): ResponseEntity<ApiResponse<String>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val message = adminService.promoteStudentsYear(
            headId = requesterId,
            fromYear = request.fromYear,
            toYear = request.toYear,
            dept = request.dept
        )
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    /**
     * Bulk delete students by filters or selected list.
     * SECURITY: Only HEAD can use this endpoint.
     *
     * @param request BulkDeleteRequest with filters or specific student IDs
     * @return Success message with count of deleted students
     */
    @DeleteMapping("/students/bulk")
    fun bulkDelete(
        @RequestHeader("Authorization") authHeader: String,
        @RequestBody request: com.barath.common.dto.BulkDeleteRequest
    ): ResponseEntity<ApiResponse<String>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val message = adminService.bulkDeleteStudents(
            headId = requesterId,
            year = request.year,
            dept = request.dept,
            regnos = request.regnos
        )
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @GetMapping("/search")
    fun searchStudents(
        @RequestHeader("Authorization") authHeader: String,
        @RequestParam query: String
    ): ResponseEntity<ApiResponse<ManagedStudentsResponse>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val response = adminService.searchStudents(requesterId, query)
        return ResponseEntity.ok(ApiResponse(success = true, data = response))
    }

    @PutMapping("/student/update")
    fun updateStudent(
        @RequestHeader("Authorization") authHeader: String,
        @RequestBody request: com.barath.common.dto.UpdateStudentRequest
    ): ResponseEntity<ApiResponse<String>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val message = adminService.updateStudentDetails(
            headId = requesterId,
            targetId = request.targetId,
            newYear = request.newYear,
            newDept = request.newDept,
            newGender = request.newGender
        )
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @PutMapping("/student/role")
    fun updateUserRole(
        @RequestHeader("Authorization") authHeader: String,
        @RequestParam targetId: String,
        @RequestParam newRole: String
    ): ResponseEntity<ApiResponse<String>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val message = adminService.updateUserRole(requesterId, targetId, newRole)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @GetMapping("/students/counts")
    fun getStudentCounts(
        @RequestHeader("Authorization") authHeader: String,
        @RequestParam(required = false) dept: String?
    ): ResponseEntity<ApiResponse<com.barath.common.dto.StudentCountResponse>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val response = adminService.getStudentCounts(requesterId, dept)
        return ResponseEntity.ok(ApiResponse(success = true, data = response))
    }

    @DeleteMapping("/students/final-year")
    fun deleteFinalYear(
        @RequestHeader("Authorization") authHeader: String,
        @RequestBody request: com.barath.common.dto.DeleteFinalYearRequest
    ): ResponseEntity<ApiResponse<String>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val message = adminService.deleteFinalYearStudents(requesterId, request.dept, request.confirmation)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @PostMapping("/students/promote-cascade")
    fun promoteCascade(
        @RequestHeader("Authorization") authHeader: String,
        @RequestBody request: com.barath.common.dto.CascadePromoteRequest
    ): ResponseEntity<ApiResponse<String>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val message = adminService.cascadePromotion(requesterId, request.dept, request.confirmation)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @PostMapping("/transfer-access")
    fun transferAdminAccess(
        @RequestHeader("Authorization") authHeader: String,
        @RequestBody request: com.barath.common.dto.TransferAdminAccessRequest
    ): ResponseEntity<ApiResponse<String>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val message = adminService.transferAdminAccess(requesterId, request.targetUserId, request.confirmation)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @GetMapping("/student/{id}/details")
    fun getStudentDetails(
        @RequestHeader("Authorization") authHeader: String,
        @PathVariable id: String
    ): ResponseEntity<ApiResponse<com.barath.common.dto.StudentDetailsDTO>> {
        val response = adminService.getStudentDetails(id)
        return ResponseEntity.ok(ApiResponse(success = true, data = response))
    }

    @PostMapping("/student/admin-edit")
    fun adminEditStudent(
        @RequestHeader("Authorization") authHeader: String,
        @RequestBody request: com.barath.common.dto.AdminEditRequest
    ): ResponseEntity<ApiResponse<String>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val message = adminService.updateStudentField(requesterId, request)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @GetMapping("/student/{id}/admin-logs")
    fun getAdminLogs(
        @RequestHeader("Authorization") authHeader: String,
        @PathVariable id: String
    ): ResponseEntity<ApiResponse<List<com.barath.common.dto.AdminLogEntryDTO>>> {
        val logs = adminService.getAdminLogs(id)
        return ResponseEntity.ok(ApiResponse(success = true, data = logs))
    }

    @DeleteMapping("/student/admin-logs/{logId}")
    fun clearAdminLog(
        @RequestHeader("Authorization") authHeader: String,
        @PathVariable logId: Long
    ): ResponseEntity<ApiResponse<String>> {
        val userId = getUserIdFromHeader(authHeader)
        val message = adminService.clearAdminLog(logId, userId)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    /**
     * Toggle individual user enabled status
     */
    @PostMapping("/toggle-user-status")
    fun toggleUserStatus(
        @RequestHeader("Authorization") authHeader: String,
        @RequestBody request: com.barath.common.dto.ToggleUserStatusRequest
    ): ResponseEntity<ApiResponse<com.barath.common.dto.ToggleUserStatusResponse>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val response = userDisableService.toggleUserEnabled(
            adminId = requesterId,
            targetUserId = request.targetUserId,
            enabled = request.enabled,
            disableOption = request.disableOption,
            customDate = request.customDate,
            reason = request.reason
        )
        return ResponseEntity.ok(ApiResponse(success = true, data = response))
    }

    /**
     * Disable entire class (dept + year, both genders)
     * Only HEAD can use this
     */
    @PostMapping("/disable-class")
    fun disableClass(
        @RequestHeader("Authorization") authHeader: String,
        @RequestBody request: com.barath.common.dto.DisableClassRequest
    ): ResponseEntity<ApiResponse<com.barath.common.dto.BulkDisableResponse>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val response = userDisableService.disableClass(
            adminId = requesterId,
            dept = request.dept,
            year = request.year,
            enabled = request.enabled,
            disableOption = request.disableOption,
            customDate = request.customDate,
            reason = request.reason
        )
        return ResponseEntity.ok(ApiResponse(success = true, data = response))
    }

    /**
     * Disable entire year (all depts, both genders)
     * Only HEAD can use this
     */
    @PostMapping("/disable-year")
    fun disableYear(
        @RequestHeader("Authorization") authHeader: String,
        @RequestBody request: com.barath.common.dto.DisableYearRequest
    ): ResponseEntity<ApiResponse<com.barath.common.dto.BulkDisableResponse>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val response = userDisableService.disableYear(
            adminId = requesterId,
            year = request.year,
            enabled = request.enabled,
            disableOption = request.disableOption,
            customDate = request.customDate,
            reason = request.reason
        )
        return ResponseEntity.ok(ApiResponse(success = true, data = response))
    }
}

