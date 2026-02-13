package com.barath.gceshostel.data.repository

import com.barath.common.data.AdminLevel
import com.barath.common.dto.CascadePromoteRequest
import com.barath.common.dto.DeleteFinalYearRequest
import com.barath.common.dto.StudentCountResponse
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.data.model.RoleUpdateRequest
import com.barath.gceshostel.domain.repository.AdminRepository
import kotlinx.coroutines.flow.firstOrNull
import javax.inject.Inject

class AdminRepositoryImpl @Inject constructor(
    private val apiService: ApiService,
    private val sessionManager: SessionManager
) : AdminRepository {

    override suspend fun updateUserRole(targetUserId: String, newRole: AdminLevel): Result<Unit> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val token = sessionManager.getToken() ?: throw Exception("No token found")
            val request = RoleUpdateRequest(targetUserId, newRole)
            val response = apiService.updateRole("Bearer $token", request)
            if (!response.success) {
                throw Exception(response.message ?: "Failed to update role")
            }
        }

    }

    override suspend fun getMyStudents(
        scope: String?,
        filterDept: String?,
        filterYear: Int?,
        forceRefresh: Boolean
    ): Result<com.barath.common.dto.ManagedStudentsResponse> {
        // Generate unique cache key based on filters
        val cacheKey = "students_${scope}_${filterDept}_${filterYear}"

        // 1. Try cache first (unless force refresh)
        if (!forceRefresh) {
            val cached = sessionManager.getCache<com.barath.common.dto.ManagedStudentsResponse>(cacheKey)
                .firstOrNull()

            if (cached != null) {
                return Result.success(cached)
            }
        }

        // 2. Fetch from API (cache miss or force refresh)
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.getMyStudents(scope, filterDept, filterYear)
            if (response.success && response.data != null) {
                // 3. Always update cache with fresh data
                sessionManager.saveCache(cacheKey, response.data!!, ttlMinutes = 60)
                response.data!!
            } else {
                throw Exception(response.message ?: "Failed to fetch students")
            }
        }

    }

    override suspend fun addSkeletonUser(regno: String): Result<String> {
        val result = com.barath.gceshostel.data.cloud.safeApiMessage {
            val request = com.barath.common.dto.AddSkeletonUserRequest(regno)
            apiService.addSkeletonUser(request)
        }
        // Invalidate student cache after adding
        if (result.isSuccess) {
            invalidateStudentCache()
        }
        return result
    }


    override suspend fun addSingleStudent(
        regno: String,
        name: String,
        dept: String,
        year: Int,
        gender: String
    ): Result<String> {
        val result = com.barath.gceshostel.data.cloud.safeApiMessage {
            val request = com.barath.common.dto.AddSingleStudentRequest(regno, name, dept, year, gender)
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
        gender: String
    ): Result<String> {
        val result = com.barath.gceshostel.data.cloud.safeApiMessage {
            val request = com.barath.common.dto.BundleAddRequest("IGNORED", startRegNo, endRegNo, dept, year, gender)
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

    override suspend fun bulkDeleteStudents(year: Int?, dept: String?, regnos: List<String>?): Result<String> {
        val result = com.barath.gceshostel.data.cloud.safeApiMessage {
            val request = com.barath.common.dto.BulkDeleteRequest("IGNORED", year, dept, regnos)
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
        return com.barath.gceshostel.data.cloud.safeApiMessage {
            val request = com.barath.common.dto.UpdateStudentRequest(targetId, newYear, newDept, newGender)
            apiService.updateStudentDetails(request)
        }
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

    override suspend fun deleteFinalYearStudents(dept: String?, confirmation: String): Result<String> {
        return com.barath.gceshostel.data.cloud.safeApiMessage {
            val request = DeleteFinalYearRequest("IGNORED", dept, confirmation)
            apiService.deleteFinalYearStudents(request)
        }
    }

    override suspend fun promoteCascade(dept: String?, confirmation: String): Result<String> {
        return com.barath.gceshostel.data.cloud.safeApiMessage {
            val request = CascadePromoteRequest("IGNORED", dept, confirmation)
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
                // If we enabled/disabled ourselves or someone in our list, invalidate cache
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

    /**
     * Helper to invalidate all student cache variants
     */
    private suspend fun invalidateStudentCache() {
        // Invalidate all possible student cache keys
        // Since we cache by scope_dept_year, we need to clear all variants
        sessionManager.invalidateCaches(
            "students_null_null_null",
            "students_MY_HOSTEL_null_null",
            "students_MY_CLASS_null_null"
            // Note: We could be smarter here and track which keys exist,
            // but this simple approach clears the common cases
        )
        // Alternatively, clear all cache keys starting with "students_"
        // but DataStore doesn't support prefix deletion easily
    }

    override fun clearCache() {
        // In-memory cache clearing if any, or trigger explicit removal
        // For AdminRepository, mostly handled by SessionManager.clear() BUT
        // we can enforce invalidation just in case.
    }
}
