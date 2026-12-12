package com.barath.gceshostel.domain.repository

import com.barath.gceshostel.domain.model.AdmissionInput
import com.barath.gceshostel.domain.model.ExitInput
import com.barath.common.data.AdminLevel
import com.barath.common.dto.ManagedStudentsResponse
import com.barath.common.dto.StudentCountResponse

interface AdminRepository {
    suspend fun getMyStudents(
        scope: String? = null,
        filterDept: String? = null,
        filterYear: Int? = null,
        filterRole: String? = null,
        page: Int? = null,
        size: Int? = null,
        forceRefresh: Boolean = false
    ): Result<ManagedStudentsResponse>

    suspend fun addSkeletonUser(regno: String, admission: AdmissionInput = AdmissionInput()): Result<String>
    suspend fun addBundleUser(
        startRegNo: String,
        endRegNo: String,
        dept: String,
        year: Int,
        gender: String,
        admission: AdmissionInput = AdmissionInput()
    ): Result<String>

    suspend fun addSingleStudent(
        regno: String,
        dept: String,
        year: Int,
        gender: String,
        admission: AdmissionInput = AdmissionInput()
    ): Result<String>

    suspend fun removeStudent(regno: String): Result<String>
    suspend fun updateUserRole(targetUserId: String, newRole: AdminLevel): Result<Unit>
    suspend fun promoteStudents(fromYear: Int, toYear: Int, dept: String? = null): Result<String>
    suspend fun bulkDeleteStudents(
        year: Int? = null,
        dept: String? = null,
        regnos: List<String>? = null,
        exit: ExitInput = ExitInput()
    ): Result<String>

    suspend fun searchStudents(query: String): Result<ManagedStudentsResponse>
    suspend fun updateStudent(
        targetId: String,
        newYear: Int? = null,
        newDept: String? = null,
        newGender: String? = null
    ): Result<String>

    suspend fun getStudentCounts(dept: String? = null): Result<StudentCountResponse>
    suspend fun deleteFinalYearStudents(dept: String? = null, confirmation: String, lastDay: String? = null): Result<String>
    suspend fun promoteCascade(dept: String? = null, confirmation: String, academicYear: String? = null, lastDay: String? = null): Result<String>

    suspend fun completeProfile(userId: String, name: String): Result<String>
    suspend fun getProfileStatus(userId: String): Result<Boolean>

    suspend fun transferAdminAccess(targetUserId: String, confirmation: String): Result<String>


    suspend fun getStudentDetails(studentId: String): Result<com.barath.common.dto.StudentDetailsDTO>
    suspend fun updateStudentAttendance(
        targetUserId: String,
        attendance: Boolean
    ): Result<String>

    suspend fun updateStudentWeeklyPlan(
        targetUserId: String,
        weeklyPlan: com.barath.common.dto.WeeklyDietPlanRequest
    ): Result<String>

    suspend fun updateStudentNextDayMeals(
        targetUserId: String,
        nextDayMeals: com.barath.common.dto.DailyStatusRequest
    ): Result<String>

    suspend fun getAdminLogs(studentId: String): Result<List<com.barath.common.dto.AdminLogEntryDTO>>
    suspend fun clearAdminLog(logId: Long): Result<String>


    suspend fun toggleUserStatus(
        targetUserId: String,
        enabled: Boolean,
        disableOption: com.barath.common.dto.DisableOption?,
        customDate: String?,
        reason: String?
    ): Result<com.barath.common.dto.ToggleUserStatusResponse>

    suspend fun disableClass(
        dept: String,
        year: Int,
        enabled: Boolean,
        disableOption: com.barath.common.dto.DisableOption?,
        customDate: String?,
        reason: String?
    ): Result<com.barath.common.dto.BulkDisableResponse>

    suspend fun disableYear(
        year: Int,
        enabled: Boolean,
        disableOption: com.barath.common.dto.DisableOption?,
        customDate: String?,
        reason: String?
    ): Result<com.barath.common.dto.BulkDisableResponse>

    suspend fun updateSystemLock(
        isAppLocked: Boolean,
        lockMessage: String?
    ): Result<com.barath.common.dto.SystemStatusResponse>

    suspend fun updateAppMinVersion(minVersion: String): Result<String>

    suspend fun getDepartments(): Result<List<com.barath.common.dto.DepartmentDTO>>

    suspend fun clearCache()
}
