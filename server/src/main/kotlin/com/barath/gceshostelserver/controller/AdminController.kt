package com.barath.gceshostelserver.controller

import com.barath.common.dto.*
import com.barath.gceshostelserver.service.*
import com.barath.gceshostelserver.data.entity.SystemSettingsEntity
import com.barath.gceshostelserver.repository.SystemSettingsRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ResourceNotFoundException
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import jakarta.validation.Valid

@RestController
@RequestMapping("/api/admin")
class AdminController(
    private val studentManagementService: StudentManagementService,
    private val staffManagementService: StaffManagementService,
    private val studentDetailService: StudentDetailService,
    private val promotionService: PromotionService,
    private val profileService: ProfileService,
    private val roleManagementService: RoleManagementService,
    private val auditLogService: AuditLogService,
    private val userDisableService: UserDisableService,
    private val systemSettingsRepository: SystemSettingsRepository,
    private val fcmService: FCMService,
    private val userRepository: UserRepository,
    private val responsibilityGapService: ResponsibilityGapService
) {

    /** Admission details sent with a new student, or null when the client sent none. */
    private fun admission(category: String?, joinedOn: String?, note: String?) =
        if (category == null && joinedOn == null && note == null) null
        else com.barath.gceshostelserver.service.lifecycle.AdmissionDetails(category, joinedOn, note)

    @GetMapping("/manage/students")
    fun getMyStudents(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @RequestParam(required = false) scope: String?,
        @RequestParam(required = false) filterDept: String?,
        @RequestParam(required = false) filterYear: Int?,
        @RequestParam(required = false) filterRole: String?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "100") size: Int
    ) = ResponseEntity.ok(ApiResponse(success = true,
        data = studentManagementService.getStudentsForHead(requesterId, scope, filterDept, filterYear, filterRole, page, size)))

    @PostMapping("/manage/add")
    fun addSkeletonUser(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @Valid @RequestBody request: AddSkeletonUserRequest
    ): ResponseEntity<ApiResponse<String>> {
        val message = studentManagementService.addSkeletonStudent(requesterId, request.regno, admission(request.admissionCategory, request.joinedOn, request.admissionNote))
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @PostMapping("/manage/add-single")
    fun addSingleStudent(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @Valid @RequestBody request: AddSingleStudentRequest
    ): ResponseEntity<ApiResponse<String>> {
        val message = studentManagementService.addSingleStudent(requesterId, request.regno, request.dept, request.year, request.gender, admission(request.admissionCategory, request.joinedOn, request.admissionNote))
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @PostMapping("/manage/add-bundle")
    fun addBundleUser(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @Valid @RequestBody request: BundleAddRequest
    ): ResponseEntity<ApiResponse<String>> {
        val message = studentManagementService.addBundleStudents(requesterId, request.startRegNo, request.endRegNo, request.dept, request.year, request.gender, request.excludeRegNos, admission(request.admissionCategory, request.joinedOn, request.admissionNote))
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @DeleteMapping("/manage/remove/{regno}")
    fun removeStudent(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @PathVariable regno: String,
        @RequestParam(required = false) exitReason: String?,
        @RequestParam(required = false) lastDay: String?,
        @RequestParam(required = false) note: String?,
        @RequestParam(required = false) via: String?
    ): ResponseEntity<ApiResponse<String>> {
        val exit = if (exitReason == null && lastDay == null && note == null) null
            else com.barath.gceshostelserver.service.lifecycle.ExitDetails(exitReason, lastDay, note)
        val channel = if (via.equals("OFFICE", ignoreCase = true)) com.barath.gceshostelserver.service.lifecycle.ExitVia.OFFICE
            else com.barath.gceshostelserver.service.lifecycle.ExitVia.APP
        val message = studentManagementService.removeStudent(requesterId, regno, exit, channel)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    /** Records a departure known in advance; the student stays until the last day. */
    @PutMapping("/manage/students/{regno}/planned-departure")
    fun planDeparture(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @PathVariable regno: String,
        @RequestBody request: com.barath.gceshostelserver.service.lifecycle.PlannedDepartureRequest
    ): ResponseEntity<ApiResponse<com.barath.gceshostelserver.service.lifecycle.StayView>> {
        val view = studentManagementService.planDeparture(requesterId, regno, request)
        return ResponseEntity.ok(ApiResponse(success = true, message = "Departure on ${view.plannedLastDay} recorded", data = view))
    }

    @DeleteMapping("/manage/students/{regno}/planned-departure")
    fun cancelPlannedDeparture(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @PathVariable regno: String,
        @RequestParam(required = false) reason: String?
    ): ResponseEntity<ApiResponse<com.barath.gceshostelserver.service.lifecycle.StayView>> {
        val view = studentManagementService.cancelPlannedDeparture(requesterId, regno, reason)
        return ResponseEntity.ok(ApiResponse(success = true, message = "Planned departure cancelled", data = view))
    }

    @PostMapping("/manage/complete-profile")
    fun completeProfile(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @Valid @RequestBody request: CompleteProfileRequest
    ): ResponseEntity<ApiResponse<String>> {
        val targetId = if (requesterId == request.userId) {
            requesterId
        } else {
            val requester = userRepository.findById(requesterId).orElseThrow { ResourceNotFoundException("User", requesterId) }
            if (!com.barath.gceshostelserver.security.AccessPolicy.isOffice(requester)) {
                throw PermissionDeniedException("You can only complete your own profile")
            }
            request.userId
        }
        val message = profileService.completeUserProfile(targetId, request.name)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @GetMapping("/manage/profile-status/{userId}")
    fun getProfileStatus(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @PathVariable userId: String
    ): ResponseEntity<ApiResponse<Boolean>> {
        if (requesterId != userId) {
            val requester = userRepository.findById(requesterId).orElseThrow { ResourceNotFoundException("User", requesterId) }
            if (requester.role !in setOf("DEV_ADMIN", "HEAD", "HEAD_DEPT", "STAFF_ADMIN")) {
                throw PermissionDeniedException("You can only check your own profile status")
            }
        }
        val isComplete = profileService.checkProfileStatus(userId)
        return ResponseEntity.ok(ApiResponse(success = true, data = isComplete))
    }

    @PutMapping("/manage/students/promote-year")
    fun promoteYear(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @Valid @RequestBody request: PromoteYearRequest
    ): ResponseEntity<ApiResponse<String>> {
        val message = promotionService.promoteStudentsYear(requesterId, request.fromYear, request.toYear, request.dept)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @DeleteMapping("/manage/students/bulk")
    fun bulkDelete(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @Valid @RequestBody request: BulkDeleteRequest
    ): ResponseEntity<ApiResponse<String>> {
        val message = studentManagementService.bulkDeleteStudents(
            requesterId, request.year, request.dept, request.regnos,
            if (request.exitReason == null && request.lastDay == null && request.exitNote == null) null
            else com.barath.gceshostelserver.service.lifecycle.ExitDetails(request.exitReason, request.lastDay, request.exitNote)
        )
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @GetMapping("/manage/search")
    fun searchStudents(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @RequestParam query: String
    ) = ResponseEntity.ok(ApiResponse(success = true, data = studentManagementService.searchStudents(requesterId, query)))

    @PutMapping("/manage/student/update")
    fun updateStudent(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @Valid @RequestBody request: UpdateStudentRequest
    ): ResponseEntity<ApiResponse<String>> {
        val message = studentDetailService.updateStudentDetails(requesterId, request.targetId, request.newYear, request.newDept, request.newGender, request.newRegisterNumber, request.newEmail, request.scheme75)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @PutMapping("/manage/students/bulk-register-numbers")
    fun bulkUpdateRegisterNumbers(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @Valid @RequestBody request: BulkRegisterNumberUpdateRequest
    ): ResponseEntity<ApiResponse<String>> {
        val message = studentDetailService.bulkUpdateRegisterNumbers(requesterId, request.mappings)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @PutMapping("/manage/student/role")
    fun updateUserRole(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @RequestParam targetId: String,
        @RequestParam newRole: String
    ): ResponseEntity<ApiResponse<String>> {
        val message = roleManagementService.updateUserRole(requesterId, targetId, newRole)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @GetMapping("/manage/students/counts")
    fun getStudentCounts(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @RequestParam(required = false) dept: String?
    ) = ResponseEntity.ok(ApiResponse(success = true, data = studentManagementService.getStudentCounts(requesterId, dept)))

    @DeleteMapping("/manage/students/final-year")
    fun deleteFinalYear(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @Valid @RequestBody request: DeleteFinalYearRequest
    ): ResponseEntity<ApiResponse<String>> {
        val message = promotionService.deleteFinalYearStudents(requesterId, request.dept, request.confirmation, request.lastDay, request.gender)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @PostMapping("/manage/students/promote-cascade")
    fun promoteCascade(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @Valid @RequestBody request: CascadePromoteRequest
    ): ResponseEntity<ApiResponse<String>> {
        val message = promotionService.cascadePromotion(requesterId, request.dept, request.confirmation, request.academicYear, request.lastDay, request.gender)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @PostMapping("/manage/transfer-access")
    fun transferAdminAccess(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @Valid @RequestBody request: TransferAdminAccessRequest
    ): ResponseEntity<ApiResponse<String>> {
        val message = roleManagementService.transferAdminAccess(requesterId, request.targetUserId, request.confirmation)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @GetMapping("/manage/student/{id}/details")
    fun getStudentDetails(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @PathVariable id: String
    ) = ResponseEntity.ok(ApiResponse(success = true, data = studentDetailService.getStudentDetails(requesterId, id)))

    @PostMapping("/manage/student/admin-edit")
    fun adminEditStudent(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @Valid @RequestBody request: AdminEditRequest
    ): ResponseEntity<ApiResponse<String>> {
        val message = studentDetailService.updateStudentField(requesterId, request)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @GetMapping("/manage/student/{id}/admin-logs")
    fun getAdminLogs(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @PathVariable id: String
    ) = ResponseEntity.ok(ApiResponse(success = true, data = auditLogService.getAdminLogs(id)))

    @DeleteMapping("/manage/student/admin-logs/{logId}")
    fun clearAdminLog(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @PathVariable logId: Long
    ): ResponseEntity<ApiResponse<String>> {
        val message = auditLogService.clearAdminLog(logId, requesterId)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @PostMapping("/manage/toggle-user-status")
    fun toggleUserStatus(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @Valid @RequestBody request: ToggleUserStatusRequest
    ) = ResponseEntity.ok(ApiResponse(success = true, data = userDisableService.toggleUserEnabled(requesterId, request.targetUserId, request.enabled, request.disableOption, request.customDate, request.reason)))

    @PostMapping("/manage/disable-class")
    fun disableClass(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @Valid @RequestBody request: DisableClassRequest
    ) = ResponseEntity.ok(ApiResponse(success = true, data = userDisableService.disableClass(requesterId, request.dept, request.year, request.enabled, request.disableOption, request.customDate, request.reason)))

    @PostMapping("/manage/disable-year")
    fun disableYear(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @Valid @RequestBody request: DisableYearRequest
    ) = ResponseEntity.ok(ApiResponse(success = true, data = userDisableService.disableYear(requesterId, request.year, request.enabled, request.disableOption, request.customDate, request.reason)))

    /** Roles of the other hostel applications and the scope each needs (drives the GCESOffice staff form). */
    @GetMapping("/manage/app-access/catalog")
    fun getAppAccessCatalog() =
        ResponseEntity.ok(ApiResponse(success = true, data = com.barath.gceshostelserver.service.AppAccessCatalog.catalog))

    /** Mess Reduction and Outpass responsibilities no one holds, for students who need them. */
    @GetMapping("/manage/app-access/gaps")
    fun getResponsibilityGaps(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String
    ) = ResponseEntity.ok(ApiResponse(success = true, data = responsibilityGapService.view(requesterId)))

    @GetMapping("/manage/staffs")
    fun getStaffs(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String
    ) = ResponseEntity.ok(ApiResponse(success = true, data = staffManagementService.getStaffs(requesterId)))

    @PostMapping("/manage/staffs")
    fun addStaff(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @Valid @RequestBody request: AddStaffRequest
    ): ResponseEntity<ApiResponse<String>> {
        val message = staffManagementService.addStaff(requesterId, request)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @PutMapping("/manage/staffs")
    fun updateStaff(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @Valid @RequestBody request: UpdateStaffRequest
    ): ResponseEntity<ApiResponse<String>> {
        val message = staffManagementService.updateStaff(requesterId, request)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @DeleteMapping("/manage/staffs/{staffId}")
    fun removeStaff(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @PathVariable staffId: String
    ): ResponseEntity<ApiResponse<String>> {
        val message = staffManagementService.removeStaff(requesterId, staffId)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @PostMapping("/manage/staffs/{staffId}/reset-password")
    fun resetStaffPassword(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @PathVariable staffId: String
    ): ResponseEntity<ApiResponse<String>> {
        val message = staffManagementService.resetStaffPasswordToDefault(requesterId, staffId)
        return ResponseEntity.ok(ApiResponse(success = true, message = message, data = message))
    }

    @PutMapping("/system/lock", "/manage/system/lock")
    fun updateSystemLock(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @Valid @RequestBody request: UpdateSystemStatusRequest
    ): ResponseEntity<ApiResponse<SystemStatusResponse>> {
        val admin = userRepository.findById(requesterId).orElseThrow { ResourceNotFoundException("User", requesterId) }
        if (admin.role != "DEV_ADMIN") throw PermissionDeniedException("Only DEV_ADMIN can lock the entire application")

        var settings = systemSettingsRepository.findById("GLOBAL").orElse(SystemSettingsEntity())
        settings.isAppLocked = request.isAppLocked
        settings.appLockMessage = request.lockMessage
        settings = systemSettingsRepository.save(settings)
        fcmService.sendTopicNotification("announcements_all",
            if (request.isAppLocked) "App Maintenance Update" else "App Available",
            request.lockMessage ?: "Status has changed.",
            mapOf("action" to "SYSTEM_STATUS_UPDATE", "isAppLocked" to request.isAppLocked.toString(), "lockMessage" to (request.lockMessage ?: "")))

        return ResponseEntity.ok(ApiResponse(success = true, data = SystemStatusResponse(settings.isAppLocked, settings.appLockMessage)))
    }

    @PutMapping("/system/min-version")
    fun updateAppMinVersion(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @RequestParam minVersion: String
    ): ResponseEntity<ApiResponse<String>> {
        if (minVersion.isBlank() || minVersion.length > 32 || !minVersion.matches(Regex("""^\d+\.\d+\.\d+$""")))
            return ResponseEntity.badRequest().body(ApiResponse(success = false, message = "Invalid version format."))

        val admin = userRepository.findById(requesterId).orElseThrow { ResourceNotFoundException("User", requesterId) }
        if (admin.role != "DEV_ADMIN") throw PermissionDeniedException("Only DEV_ADMIN can update the minimum app version")

        var settings = systemSettingsRepository.findById("GLOBAL").orElse(SystemSettingsEntity())
        settings.appMinVersion = minVersion
        systemSettingsRepository.save(settings)
        return ResponseEntity.ok(ApiResponse(success = true, message = "App Min Version updated to $minVersion", data = minVersion))
    }

}
