package com.barath.gceshostel.data.repository

import com.barath.gceshostel.domain.model.AdmissionInput
import com.barath.gceshostel.domain.model.ExitInput
import com.barath.common.data.AdminLevel
import com.barath.common.dto.CascadePromoteRequest
import com.barath.common.dto.DeleteFinalYearRequest
import com.barath.common.dto.StudentCountResponse
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.data.model.RoleUpdateRequest
import com.barath.gceshostel.domain.repository.AdminRepository
import com.google.firebase.crashlytics.FirebaseCrashlytics
import kotlinx.coroutines.flow.firstOrNull
import javax.inject.Inject

class AdminRepositoryImpl @Inject constructor(
    private val apiService: ApiService,
    private val sessionManager: SessionManager,
    private val authRepository: dagger.Lazy<com.barath.gceshostel.domain.repository.AuthRepository>
) : AdminRepository {

    override suspend fun updateUserRole(targetUserId: String, newRole: AdminLevel): Result<Unit> {
        return try {
            val token = sessionManager.getToken() ?: throw Exception("No token found")
            val request = RoleUpdateRequest(targetUserId, newRole)
            val response = apiService.updateRole("Bearer $token", request)

            if (response.isSuccessful) {
                invalidateStudentCache()
                Result.success(Unit)
            } else {
                val errorBody = response.errorBody()?.string()
                val message = try {
                    if (errorBody != null) {
                        val match = "\"message\"\\s*:\\s*\"(.*?)\"".toRegex().find(errorBody)
                        match?.groupValues?.get(1) ?: "Failed to update role: ${response.code()}"
                    } else {
                        "Failed to update role: ${response.code()}"
                    }
                } catch (e: Exception) {
                    runCatching { FirebaseCrashlytics.getInstance().recordException(e) }
                    "Failed to update role: ${response.code()}"
                }
                Result.failure(Exception(message))
            }
        } catch (e: Exception) {
            runCatching {
                FirebaseCrashlytics.getInstance().log("Network: Failed to update role for user $targetUserId to $newRole")
                FirebaseCrashlytics.getInstance().recordException(e)
            }
            Result.failure(e)
        }

    }

    override suspend fun getMyStudents(
        scope: String?,
        filterDept: String?,
        filterYear: Int?,
        filterRole: String?,
        page: Int?,
        size: Int?,
        forceRefresh: Boolean
    ): Result<com.barath.common.dto.ManagedStudentsResponse> {

        val cacheKey = buildStudentCacheKey(scope, filterDept, filterYear, filterRole, page, size)


        if (!forceRefresh) {
            val cached = sessionManager.getCache<com.barath.common.dto.ManagedStudentsResponse>(cacheKey)
                .firstOrNull()

            if (cached != null) {
                return Result.success(cached)
            }
        }


        return com.barath.gceshostel.data.cloud.safeApiCall(sessionManager, authRepository.get()) {
            val response = apiService.getMyStudents(scope, filterDept, filterYear, filterRole, page, size)
            if (response.success && response.data != null) {

                sessionManager.saveCache(cacheKey, response.data!!, ttlMinutes = 60)
                response.data!!
            } else {
                throw Exception(response.message ?: "Failed to fetch students")
            }
        }

    }

    override suspend fun addSkeletonUser(regno: String, admission: AdmissionInput): Result<String> {
        val result = com.barath.gceshostel.data.cloud.safeApiMessage(sessionManager, authRepository.get()) {
            val request = com.barath.common.dto.AddSkeletonUserRequest(
                regno = regno,
                admissionCategory = admission.category,
                joinedOn = admission.joinedOn,
                admissionNote = admission.note
            )
            apiService.addSkeletonUser(request)
        }

        if (result.isSuccess) {
            invalidateStudentCache()
        }
        return result
    }


    override suspend fun addSingleStudent(
        regno: String,
        dept: String,
        year: Int,
        gender: String,
        admission: AdmissionInput
    ): Result<String> {
        val result = com.barath.gceshostel.data.cloud.safeApiMessage(sessionManager, authRepository.get()) {
            val request = com.barath.common.dto.AddSingleStudentRequest(
                regno = regno, dept = dept, year = year, gender = gender,
                admissionCategory = admission.category,
                joinedOn = admission.joinedOn,
                admissionNote = admission.note
            )
            apiService.addSingleStudent(request)
        }
        if (result.isSuccess) {
            invalidateStudentCache()
        }
        return result
    }


    override suspend fun addBundleUser(
        startRegNo: String,
        endRegNo: String,
        dept: String,
        year: Int,
        gender: String,
        admission: AdmissionInput
    ): Result<String> {
        val result = com.barath.gceshostel.data.cloud.safeApiMessage(sessionManager, authRepository.get()) {
            val request = com.barath.common.dto.BundleAddRequest(
                headId = "IGNORED", startRegNo = startRegNo, endRegNo = endRegNo, dept = dept, year = year, gender = gender,
                admissionCategory = admission.category,
                joinedOn = admission.joinedOn,
                admissionNote = admission.note
            )
            apiService.addBundleUser(request)
        }
        if (result.isSuccess) {
            invalidateStudentCache()
        }
        return result
    }


    override suspend fun removeStudent(regno: String): Result<String> {
        val result = com.barath.gceshostel.data.cloud.safeApiMessage {
            apiService.removeStudent(regno)
        }
        if (result.isSuccess) {
            invalidateStudentCache()
        }
        return result
    }

    override suspend fun promoteStudents(fromYear: Int, toYear: Int, dept: String?): Result<String> {
        val result = com.barath.gceshostel.data.cloud.safeApiMessage {
            val request = com.barath.common.dto.PromoteYearRequest("IGNORED", fromYear, toYear, dept)
            apiService.promoteStudents(request)
        }
        if (result.isSuccess) {
            invalidateStudentCache()
        }
        return result
    }

    override suspend fun bulkDeleteStudents(year: Int?, dept: String?, regnos: List<String>?, exit: ExitInput): Result<String> {
        val result = com.barath.gceshostel.data.cloud.safeApiMessage {
            val request = com.barath.common.dto.BulkDeleteRequest(
                headId = "IGNORED", year = year, dept = dept, regnos = regnos,
                exitReason = exit.reason, lastDay = exit.lastDay, exitNote = exit.note
            )
            apiService.bulkDeleteStudents(request)
        }
        if (result.isSuccess) {
            invalidateStudentCache()
        }
        return result
    }

    override suspend fun searchStudents(query: String): Result<com.barath.common.dto.ManagedStudentsResponse> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.searchStudents(query)
            if (response.success && response.data != null) {
                response.data!!
            } else {
                throw Exception(response.message ?: "Failed to search students")
            }
        }
    }

    override suspend fun updateStudent(
        targetId: String,
        newYear: Int?,
        newDept: String?,
        newGender: String?
    ): Result<String> {
        val result = com.barath.gceshostel.data.cloud.safeApiMessage {
            val request = com.barath.common.dto.UpdateStudentRequest(targetId, newYear, newDept, newGender)
            apiService.updateStudentDetails(request)
        }
        if (result.isSuccess) {
            invalidateStudentCache()
        }
        return result
    }

    override suspend fun getStudentCounts(dept: String?): Result<StudentCountResponse> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.getStudentCounts(dept)
            if (response.success && response.data != null) {
                response.data!!
            } else {
                throw Exception(response.message ?: "Failed to fetch student counts")
            }
        }
    }

    override suspend fun deleteFinalYearStudents(dept: String?, confirmation: String, lastDay: String?): Result<String> {
        return com.barath.gceshostel.data.cloud.safeApiMessage {
            val request = DeleteFinalYearRequest(headId = "IGNORED", dept = dept, confirmation = confirmation, lastDay = lastDay)
            apiService.deleteFinalYearStudents(request)
        }
    }

    override suspend fun promoteCascade(dept: String?, confirmation: String, academicYear: String?, lastDay: String?): Result<String> {
        return com.barath.gceshostel.data.cloud.safeApiMessage {
            val request = CascadePromoteRequest(
                headId = "IGNORED", dept = dept, confirmation = confirmation,
                academicYear = academicYear?.trim()?.takeIf { it.isNotEmpty() }, lastDay = lastDay
            )
            apiService.promoteCascade(request)
        }
    }

    override suspend fun completeProfile(userId: String, name: String): Result<String> {
        return com.barath.gceshostel.data.cloud.safeApiMessage {
            val request = com.barath.common.dto.CompleteProfileRequest(userId = userId, name = name)
            apiService.completeProfile(request)
        }
    }

    override suspend fun getProfileStatus(userId: String): Result<Boolean> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.getProfileStatus(userId)
            if (response.success && response.data != null) {
                response.data!!
            } else {
                throw Exception(response.message)
            }
        }
    }

    override suspend fun transferAdminAccess(targetUserId: String, confirmation: String): Result<String> {
        return com.barath.gceshostel.data.cloud.safeApiMessage {
            val request = com.barath.common.dto.TransferAdminAccessRequest(
                currentHeadId = "IGNORED",
                targetUserId = targetUserId,
                confirmation = confirmation
            )
            apiService.transferAdminAccess(request)
        }
    }

    override suspend fun getStudentDetails(studentId: String): Result<com.barath.common.dto.StudentDetailsDTO> {
        return try {
            val response = apiService.getStudentDetails(studentId)
            if (response.success && response.data != null) {
                Result.success(response.data!!)
            } else {
                Result.failure(Exception(response.message ?: "Failed to fetch student details"))
            }
        } catch (e: Exception) {
            runCatching { FirebaseCrashlytics.getInstance().recordException(e) }
            Result.failure(e)
        }
    }

    override suspend fun updateStudentAttendance(targetUserId: String, attendance: Boolean): Result<String> {
        return try {
            val request = com.barath.common.dto.AdminEditRequest(
                targetUserId = targetUserId,
                field = com.barath.common.dto.EditField.ATTENDANCE,
                attendance = attendance,
                weeklyPlan = null
            )
            val response = apiService.updateStudentField(request)
            if (response.success) {
                Result.success(response.message ?: "Attendance updated")
            } else {
                Result.failure(Exception(response.message))
            }
        } catch (e: Exception) {
            runCatching { FirebaseCrashlytics.getInstance().recordException(e) }
            Result.failure(e)
        }
    }

    override suspend fun updateStudentWeeklyPlan(
        targetUserId: String,
        weeklyPlan: com.barath.common.dto.WeeklyDietPlanRequest
    ): Result<String> {
        return try {
            val request = com.barath.common.dto.AdminEditRequest(
                targetUserId = targetUserId,
                field = com.barath.common.dto.EditField.WEEKLY_PLAN,
                attendance = null,
                weeklyPlan = weeklyPlan
            )
            val response = apiService.updateStudentField(request)
            if (response.success) {
                Result.success(response.message ?: "Weekly plan updated")
            } else {
                Result.failure(Exception(response.message))
            }
        } catch (e: Exception) {
            runCatching { FirebaseCrashlytics.getInstance().recordException(e) }
            Result.failure(e)
        }
    }

    override suspend fun updateStudentNextDayMeals(
        targetUserId: String,
        nextDayMeals: com.barath.common.dto.DailyStatusRequest
    ): Result<String> {
        return com.barath.gceshostel.data.cloud.safeApiMessage {
            val request = com.barath.common.dto.AdminEditRequest(
                targetUserId = targetUserId,
                field = com.barath.common.dto.EditField.NEXT_DAY_MEALS,
                nextDayMeals = nextDayMeals
            )
            apiService.updateStudentField(request)
        }
    }

    override suspend fun getAdminLogs(studentId: String): Result<List<com.barath.common.dto.AdminLogEntryDTO>> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.getAdminLogs(studentId)
            if (response.success && response.data != null) {
                response.data!!
            } else {
                throw Exception(response.message ?: "Failed to fetch admin logs")
            }
        }
    }

    override suspend fun clearAdminLog(logId: Long): Result<String> {
        return com.barath.gceshostel.data.cloud.safeApiMessage {
            apiService.clearAdminLog(logId)
        }
    }

    override suspend fun toggleUserStatus(
        targetUserId: String,
        enabled: Boolean,
        disableOption: com.barath.common.dto.DisableOption?,
        customDate: String?,
        reason: String?
    ): Result<com.barath.common.dto.ToggleUserStatusResponse> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val request = com.barath.common.dto.ToggleUserStatusRequest(
                targetUserId = targetUserId,
                enabled = enabled,
                disableOption = disableOption,
                customDate = customDate,
                reason = reason
            )
            val response = apiService.toggleUserStatus(request)
            if (response.success && response.data != null) {

                invalidateStudentCache()
                response.data!!
            } else {
                throw Exception(response.message ?: "Failed to update user status")
            }
        }
    }

    override suspend fun disableClass(
        dept: String,
        year: Int,
        enabled: Boolean,
        disableOption: com.barath.common.dto.DisableOption?,
        customDate: String?,
        reason: String?
    ): Result<com.barath.common.dto.BulkDisableResponse> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val request = com.barath.common.dto.DisableClassRequest(
                dept = dept,
                year = year,
                enabled = enabled,
                disableOption = disableOption,
                customDate = customDate,
                reason = reason
            )
            val response = apiService.disableClass(request)
            if (response.success && response.data != null) {
                invalidateStudentCache()
                response.data!!
            } else {
                throw Exception(response.message ?: "Failed to update class status")
            }
        }
    }

    override suspend fun disableYear(
        year: Int,
        enabled: Boolean,
        disableOption: com.barath.common.dto.DisableOption?,
        customDate: String?,
        reason: String?
    ): Result<com.barath.common.dto.BulkDisableResponse> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val request = com.barath.common.dto.DisableYearRequest(
                year = year,
                enabled = enabled,
                disableOption = disableOption,
                customDate = customDate,
                reason = reason
            )
            val response = apiService.disableYear(request)
            if (response.success && response.data != null) {
                invalidateStudentCache()
                response.data!!
            } else {
                throw Exception(response.message ?: "Failed to update year status")
            }
        }
    }

    override suspend fun updateSystemLock(
        isAppLocked: Boolean,
        lockMessage: String?
    ): Result<com.barath.common.dto.SystemStatusResponse> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val request = com.barath.common.dto.UpdateSystemStatusRequest(
                isAppLocked = isAppLocked,
                lockMessage = lockMessage
            )
            val response = apiService.updateSystemLock(request)
            if (response.success && response.data != null) {
                response.data!!
            } else {
                throw Exception(response.message ?: "Failed to update system lock status")
            }
        }
    }

    override suspend fun updateAppMinVersion(minVersion: String): Result<String> {
        return com.barath.gceshostel.data.cloud.safeApiMessage {
            apiService.updateAppMinVersion(minVersion)
        }
    }

    override suspend fun getDepartments(): Result<List<com.barath.common.dto.DepartmentDTO>> {
        val cached = sessionManager.getCache<List<com.barath.common.dto.DepartmentDTO>>("departments_list").firstOrNull()
        if (cached != null) {
            return Result.success(cached)
        }
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.getDepartments()
            if (response.success && response.data != null) {
                sessionManager.saveCache("departments_list", response.data!!, ttlMinutes = 1440)
                response.data!!
            } else {
                throw Exception(response.message ?: "Failed to fetch departments")
            }
        }
    }

    private fun buildStudentCacheKey(scope: String?, dept: String?, year: Int?, role: String?, page: Int?, size: Int?): String {
        return "students_${scope}_${dept}_${year}_${role}_${page}_${size}"
    }

    private suspend fun invalidateStudentCache() {
        sessionManager.invalidateCachesByPrefix("students_")
    }

    override suspend fun clearCache() {
        sessionManager.invalidateCachesByPrefix("students_")
    }
}
