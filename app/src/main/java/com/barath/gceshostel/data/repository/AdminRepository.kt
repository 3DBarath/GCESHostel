package com.barath.gceshostel.data.repository

import com.barath.common.dto.AddSkeletonUserRequest
import com.barath.common.dto.CompleteProfileRequest
import com.barath.common.dto.ManagedStudentsResponse
import com.barath.gceshostel.data.api.AdminApi
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repository for admin/class representative user management operations
 */
@Singleton
class AdminRepository @Inject constructor(
    private val adminApi: AdminApi
) {

    // In-memory cache
    private var cachedStudents: ManagedStudentsResponse? = null
    private var lastFilterDept: String? = null
    private var lastFilterYear: Int? = null
    private var lastUserId: String? = null

    suspend fun getMyStudents(userId: String, filterDept: String? = null, filterYear: Int? = null): Result<ManagedStudentsResponse> {
        // Return cache if available and params match
        if (cachedStudents != null && lastUserId == userId && lastFilterDept == filterDept && lastFilterYear == filterYear) {
            return Result.success(cachedStudents!!)
        }

        return try {
            val response = adminApi.getMyStudents(userId, filterDept, filterYear)
            if (response.success && response.data != null) {
                // Update cache
                cachedStudents = response.data
                lastUserId = userId
                lastFilterDept = filterDept
                lastFilterYear = filterYear
                Result.success(response.data!!)
            } else {
                Result.failure(Exception(response.message ?: "Failed to fetch students"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun invalidateCache() {
        cachedStudents = null
    }

    suspend fun addSkeletonUser(headUserId: String, regno: String): Result<String> {
        return try {
            val response = adminApi.addSkeletonUser(
                headUserId = headUserId,
                request = AddSkeletonUserRequest(regno = regno)
            )
            if (response.success) {
                invalidateCache()
                Result.success(response.message ?: "Student added successfully")
            } else {
                Result.failure(Exception(response.message ?: "Failed to add student"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addBundleUser(headUserId: String, startRegNo: String, endRegNo: String, dept: String, year: Int, gender: String): Result<String> {
        return try {
            val request = com.barath.common.dto.BundleAddRequest(
                headId = headUserId,
                startRegNo = startRegNo,
                endRegNo = endRegNo,
                dept = dept,
                year = year,
                gender = gender
            )
            val response = adminApi.addBundleUser(request)
            if (response.success) {
                invalidateCache()
                Result.success(response.message ?: "Students added successfully")
            } else {
                Result.failure(Exception(response.message ?: "Failed to add students"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun removeStudent(headUserId: String, regno: String): Result<String> {
        return try {
            val response = adminApi.removeStudent(regno, headUserId) // Fixed: regno first
            if (response.success) {
                invalidateCache()
                Result.success(response.message ?: "Student removed successfully")
            } else {
                Result.failure(Exception(response.message ?: "Failed to remove student"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun completeProfile(userId: String, name: String): Result<String> {
        return try {
            val response = adminApi.completeProfile(
                CompleteProfileRequest(userId = userId, name = name)
            )
            if (response.success) {
                Result.success(response.message ?: "Profile completed")
            } else {
                Result.failure(Exception(response.message ?: "Failed to complete profile"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getProfileStatus(userId: String): Result<Boolean> {
        return try {
            val response = adminApi.getProfileStatus(userId)
            if (response.success && response.data != null) {
                Result.success(response.data!!)
            } else {
                Result.failure(Exception(response.message ?: "Failed to get profile status"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun promoteStudents(headId: String, fromYear: Int, toYear: Int, dept: String? = null): Result<String> {
        return try {
            val request = com.barath.common.dto.PromoteYearRequest(
                headId = headId,
                fromYear = fromYear,
                toYear = toYear,
                dept = dept
            )
            val response = adminApi.promoteYear(request)
            if (response.success) {
                invalidateCache()
                Result.success(response.message ?: "Students promoted successfully")
            } else {
                Result.failure(Exception(response.message ?: "Failed to promote students"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun bulkDeleteStudents(headId: String, year: Int? = null, dept: String? = null, regnos: List<String>? = null): Result<String> {
        return try {
            val request = com.barath.common.dto.BulkDeleteRequest(
                headId = headId,
                year = year,
                dept = dept,
                regnos = regnos
            )
            val response = adminApi.bulkDelete(request)
            if (response.success) {
                invalidateCache()
                Result.success(response.message ?: "Students deleted successfully")
            } else {
                Result.failure(Exception(response.message ?: "Failed to delete students"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
