package com.barath.gceshostelserver.controller

import com.barath.common.dto.AddSkeletonUserRequest
import com.barath.common.dto.ApiResponse
import com.barath.common.dto.CompleteProfileRequest
import com.barath.common.dto.ManagedStudentsResponse
import com.barath.gceshostelserver.service.AdminService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

/**
 * Controller for admin/class representative user management operations.
 * Accessible by HEAD_DEPT, HEAD_HOSTEL, and MR admin levels.
 */
@RestController
@RequestMapping("/api/admin/manage")
class AdminController(
    private val adminService: AdminService
) {

    /**
     * Get all students managed by a HEAD (same year, dept, gender).
     * Only shows regular students (admin_level = NONE).
     *
     * @param userId The ID of the HEAD user
     * @return List of managed students with class info
     */
    @GetMapping("/students")
    fun getMyStudents(@RequestParam userId: String): ResponseEntity<ApiResponse<ManagedStudentsResponse>> {
        val response = adminService.getStudentsForHead(userId)
        return ResponseEntity.ok(ApiResponse(success = true, data = response))
    }

    /**
     * Add a skeleton student with profile inherited from HEAD.
     * Creates user with:
     * - ID = regno
     * - Password = regno (default)
     * - Name = "Student [regno]" (placeholder)
     * - Year, Dept, Gender = copied from HEAD
     * - isProfileComplete = false (triggers name dialog on first login)
     *
     * @param headUserId The ID of the HEAD user adding the student
     * @param request The skeleton user creation request containing regno
     * @return Success message with default password info
     */
    @PostMapping("/add")
    fun addSkeletonUser(
        @RequestParam headUserId: String,
        @RequestBody request: AddSkeletonUserRequest
    ): ResponseEntity<ApiResponse<String>> {
        val message = adminService.addSkeletonStudent(headUserId, request.regno)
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
        @RequestParam headUserId: String,
        @PathVariable regno: String
    ): ResponseEntity<ApiResponse<String>> {
        val message = adminService.removeStudent(headUserId, regno)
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
}
