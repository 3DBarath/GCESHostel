package com.barath.gceshostelserver.controller

import com.barath.common.dto.AddSkeletonUserRequest
import com.barath.common.dto.ApiResponse
import com.barath.common.dto.CompleteProfileRequest
import com.barath.common.dto.ManagedStudentsResponse
import com.barath.gceshostelserver.service.AdminService
import com.barath.gceshostelserver.service.UserDisableService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*


@RestController
@RequestMapping("/api/admin")
class AdminController(
    private val adminService: AdminService,
    private val jwtUtils: com.barath.gceshostelserver.security.JwtUtils,
    private val userDisableService: UserDisableService,
    private val systemSettingsRepository: com.barath.gceshostelserver.repository.SystemSettingsRepository,
    private val fcmService: com.barath.gceshostelserver.service.FCMService,
    private val userRepository: com.barath.gceshostelserver.repository.UserRepository
) {

    private fun getUserIdFromHeader(authHeader: String): String {
        val token = authHeader.replace("Bearer ", "")
        if (!jwtUtils.validateToken(token)) throw com.barath.common.exception.PermissionDeniedException("Invalid Token")
        return jwtUtils.getUserIdFromToken(token)
    }


    @GetMapping("/manage/students")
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


    @PostMapping("/manage/add")
    fun addSkeletonUser(
        @RequestHeader("Authorization") authHeader: String,
        @RequestBody request: AddSkeletonUserRequest
    ): ResponseEntity<ApiResponse<String>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val message = adminService.addSkeletonStudent(requesterId, request.regno)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @PostMapping("/manage/add-single")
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

    @PostMapping("/manage/add-bundle")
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


    @DeleteMapping("/manage/remove/{regno}")
    fun removeStudent(
        @RequestHeader("Authorization") authHeader: String,
        @PathVariable regno: String
    ): ResponseEntity<ApiResponse<String>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val message = adminService.removeStudent(requesterId, regno)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }


    @PostMapping("/manage/complete-profile")
    fun completeProfile(@RequestBody request: CompleteProfileRequest): ResponseEntity<ApiResponse<String>> {
        val message = adminService.completeUserProfile(request.userId, request.name)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }


    @GetMapping("/manage/profile-status/{userId}")
    fun getProfileStatus(@PathVariable userId: String): ResponseEntity<ApiResponse<Boolean>> {
        val isComplete = adminService.checkProfileStatus(userId)
        return ResponseEntity.ok(ApiResponse(success = true, data = isComplete))
    }


    @PutMapping("/manage/students/promote-year")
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


    @DeleteMapping("/manage/students/bulk")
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

    @GetMapping("/manage/search")
    fun searchStudents(
        @RequestHeader("Authorization") authHeader: String,
        @RequestParam query: String
    ): ResponseEntity<ApiResponse<ManagedStudentsResponse>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val response = adminService.searchStudents(requesterId, query)
        return ResponseEntity.ok(ApiResponse(success = true, data = response))
    }

    @PutMapping("/manage/student/update")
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
            newGender = request.newGender,
            newRegisterNumber = request.newRegisterNumber
        )
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @PutMapping("/manage/student/role")
    fun updateUserRole(
        @RequestHeader("Authorization") authHeader: String,
        @RequestParam targetId: String,
        @RequestParam newRole: String
    ): ResponseEntity<ApiResponse<String>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val message = adminService.updateUserRole(requesterId, targetId, newRole)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @GetMapping("/manage/students/counts")
    fun getStudentCounts(
        @RequestHeader("Authorization") authHeader: String,
        @RequestParam(required = false) dept: String?
    ): ResponseEntity<ApiResponse<com.barath.common.dto.StudentCountResponse>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val response = adminService.getStudentCounts(requesterId, dept)
        return ResponseEntity.ok(ApiResponse(success = true, data = response))
    }

    @DeleteMapping("/manage/students/final-year")
    fun deleteFinalYear(
        @RequestHeader("Authorization") authHeader: String,
        @RequestBody request: com.barath.common.dto.DeleteFinalYearRequest
    ): ResponseEntity<ApiResponse<String>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val message = adminService.deleteFinalYearStudents(requesterId, request.dept, request.confirmation)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @PostMapping("/manage/students/promote-cascade")
    fun promoteCascade(
        @RequestHeader("Authorization") authHeader: String,
        @RequestBody request: com.barath.common.dto.CascadePromoteRequest
    ): ResponseEntity<ApiResponse<String>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val message = adminService.cascadePromotion(requesterId, request.dept, request.confirmation)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @PostMapping("/manage/transfer-access")
    fun transferAdminAccess(
        @RequestHeader("Authorization") authHeader: String,
        @RequestBody request: com.barath.common.dto.TransferAdminAccessRequest
    ): ResponseEntity<ApiResponse<String>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val message = adminService.transferAdminAccess(requesterId, request.targetUserId, request.confirmation)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @GetMapping("/manage/student/{id}/details")
    fun getStudentDetails(
        @RequestHeader("Authorization") authHeader: String,
        @PathVariable id: String
    ): ResponseEntity<ApiResponse<com.barath.common.dto.StudentDetailsDTO>> {
        val response = adminService.getStudentDetails(id)
        return ResponseEntity.ok(ApiResponse(success = true, data = response))
    }

    @PostMapping("/manage/student/admin-edit")
    fun adminEditStudent(
        @RequestHeader("Authorization") authHeader: String,
        @RequestBody request: com.barath.common.dto.AdminEditRequest
    ): ResponseEntity<ApiResponse<String>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val message = adminService.updateStudentField(requesterId, request)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @GetMapping("/manage/student/{id}/admin-logs")
    fun getAdminLogs(
        @RequestHeader("Authorization") authHeader: String,
        @PathVariable id: String
    ): ResponseEntity<ApiResponse<List<com.barath.common.dto.AdminLogEntryDTO>>> {
        val logs = adminService.getAdminLogs(id)
        return ResponseEntity.ok(ApiResponse(success = true, data = logs))
    }

    @DeleteMapping("/manage/student/admin-logs/{logId}")
    fun clearAdminLog(
        @RequestHeader("Authorization") authHeader: String,
        @PathVariable logId: Long
    ): ResponseEntity<ApiResponse<String>> {
        val userId = getUserIdFromHeader(authHeader)
        val message = adminService.clearAdminLog(logId, userId)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }


    @PostMapping("/manage/toggle-user-status")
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


    @PostMapping("/manage/disable-class")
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


    @PostMapping("/manage/disable-year")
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

    @GetMapping("/manage/staffs")
    fun getStaffs(
        @RequestHeader("Authorization") authHeader: String
    ): ResponseEntity<ApiResponse<com.barath.common.dto.ManagedStaffsResponse>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val response = adminService.getStaffs(requesterId)
        return ResponseEntity.ok(ApiResponse(success = true, data = response))
    }

    @PostMapping("/manage/staffs")
    fun addStaff(
        @RequestHeader("Authorization") authHeader: String,
        @RequestBody request: com.barath.common.dto.AddStaffRequest
    ): ResponseEntity<ApiResponse<String>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val message = adminService.addStaff(requesterId, request)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @PutMapping("/manage/staffs")
    fun updateStaff(
        @RequestHeader("Authorization") authHeader: String,
        @RequestBody request: com.barath.common.dto.UpdateStaffRequest
    ): ResponseEntity<ApiResponse<String>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val message = adminService.updateStaff(requesterId, request)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @DeleteMapping("/manage/staffs/{staffId}")
    fun removeStaff(
        @RequestHeader("Authorization") authHeader: String,
        @PathVariable staffId: String
    ): ResponseEntity<ApiResponse<String>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val message = adminService.removeStaff(requesterId, staffId)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @PutMapping("/system/lock")
    fun updateSystemLock(
        @RequestHeader("Authorization") authHeader: String,
        @RequestBody request: com.barath.common.dto.UpdateSystemStatusRequest
    ): ResponseEntity<ApiResponse<com.barath.common.dto.SystemStatusResponse>> {
        val requesterId = getUserIdFromHeader(authHeader)
        val admin = userRepository.findById(requesterId).orElseThrow { com.barath.common.exception.ResourceNotFoundException("User", requesterId) }
        if (admin.role != "DEV_ADMIN") {
            throw com.barath.common.exception.PermissionDeniedException("Only DEV_ADMIN can lock the entire application")
        }

        var settings = systemSettingsRepository.findById("GLOBAL").orElse(
            com.barath.gceshostelserver.data.entity.SystemSettingsEntity()
        )
        
        settings.isAppLocked = request.isAppLocked
        settings.appLockMessage = request.lockMessage
        settings = systemSettingsRepository.save(settings)
        
        val title = if (request.isAppLocked) "App Maintenance Update" else "App Available"
        val body = request.lockMessage ?: "Status has changed."
        
        fcmService.sendTopicNotification(
            topic = "announcements_all", // assuming all users subscribe to this
            title = title,
            body = body,
            data = mapOf(
                "action" to "SYSTEM_STATUS_UPDATE",
                "isAppLocked" to request.isAppLocked.toString(),
                "lockMessage" to (request.lockMessage ?: "")
            )
        )
        
        return ResponseEntity.ok(ApiResponse(success = true, data = com.barath.common.dto.SystemStatusResponse(
            isAppLocked = settings.isAppLocked,
            lockMessage = settings.appLockMessage
        )))
    }

    @PutMapping("/system/min-version")
    fun updateAppMinVersion(
        @RequestHeader("Authorization") authHeader: String,
        @RequestParam minVersion: String
    ): ResponseEntity<ApiResponse<String>> {
        if (minVersion.isBlank() || minVersion.length > 32 || !minVersion.matches(Regex("""^\d+\.\d+\.\d+$"""))) {
            return ResponseEntity.badRequest().body(ApiResponse(
                success = false,
                message = "Invalid version format. Must be X.Y.Z (e.g. 1.0.5) and <= 32 characters."
            ))
        }

        val requesterId = getUserIdFromHeader(authHeader)
        val admin = userRepository.findById(requesterId).orElseThrow { com.barath.common.exception.ResourceNotFoundException("User", requesterId) }
        if (admin.role != "DEV_ADMIN") {
            throw com.barath.common.exception.PermissionDeniedException("Only DEV_ADMIN can update the minimum app version")
        }

        var settings = systemSettingsRepository.findById("GLOBAL").orElse(
            com.barath.gceshostelserver.data.entity.SystemSettingsEntity()
        )
        settings.appMinVersion = minVersion
        systemSettingsRepository.save(settings)

        return ResponseEntity.ok(ApiResponse(success = true, message = "App Min Version updated to $minVersion", data = minVersion))
    }
}

