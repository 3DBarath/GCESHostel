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
) : com.barath.gceshostel.domain.repository.AdminRepository { // Explicitly implement interface

    // In-memory cache
    private var cachedStudents: ManagedStudentsResponse? = null
    private var lastFilterDept: String? = null
    private var lastFilterYear: Int? = null
    private var lastScope: String? = null
    // Removed lastUserId as it's no longer a dependency

    override suspend fun getMyStudents(scope: String?, filterDept: String?, filterYear: Int?): Result<ManagedStudentsResponse> {
        // Return cache if available and params match
        if (cachedStudents != null && lastFilterDept == filterDept && lastFilterYear == filterYear && lastScope == scope) {
            return Result.success(cachedStudents!!)
        }

        return try {
            val response = adminApi.getMyStudents(scope, filterDept, filterYear)
            if (response.success && response.data != null) {
                // Update cache
                cachedStudents = response.data
                lastFilterDept = filterDept
                lastFilterYear = filterYear
                lastScope = scope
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

    override suspend fun addSkeletonUser(regno: String): Result<String> {
        return try {
            val response = adminApi.addSkeletonUser(request = AddSkeletonUserRequest(regno = regno))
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

    override suspend fun addBundleUser(startRegNo: String, endRegNo: String, dept: String, year: Int, gender: String): Result<String> {
        return try {
            // Note: Api still might expect headId in body if DTO has it, but controller ignores it.
            // We can pass empty string for headId if forced by DTO, or construct DTO properly.
            // Assuming we pass dummy headId as backend uses token.
            val request = com.barath.common.dto.BundleAddRequest(
                headId = "token_user", // Backend ignores this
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

    override suspend fun removeStudent(regno: String): Result<String> {
        return try {
            val response = adminApi.removeStudent(regno)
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

    override suspend fun promoteStudents(fromYear: Int, toYear: Int, dept: String?): Result<String> {
        return try {
             val request = com.barath.common.dto.PromoteYearRequest(
                headId = "token_user",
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

    override suspend fun bulkDeleteStudents(year: Int?, dept: String?, regnos: List<String>?): Result<String> {
        return try {
            val request = com.barath.common.dto.BulkDeleteRequest(
                headId = "token_user",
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
    
    override suspend fun updateUserRole(targetUserId: String, newRole: com.barath.common.data.AdminLevel): Result<Unit> {
        return try {
            val response = adminApi.updateUserRole(targetUserId, newRole.name)
            if (response.success) {
                invalidateCache()
                Result.success(Unit)
            } else {
                Result.failure(Exception(response.message ?: "Failed to update role"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    override suspend fun searchStudents(query: String): Result<ManagedStudentsResponse> {
        return try {
            val response = adminApi.searchStudents(query)
            if (response.success && response.data != null) {
                Result.success(response.data!!)
            } else {
                Result.failure(Exception(response.message ?: "Search failed"))
            }
        } catch(e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateStudent(targetId: String, newYear: Int?, newDept: String?, newGender: String?): Result<String> {
        return try {
            val request = com.barath.common.dto.UpdateStudentRequest(
                targetId = targetId,
                newYear = newYear,
                newDept = newDept,
                newGender = newGender
            )
            val response = adminApi.updateStudent(request)
            if (response.success) {
                invalidateCache()
                Result.success(response.message ?: "Student updated")
            } else {
                Result.failure(Exception(response.message ?: "Update failed"))
            }
        } catch(e: Exception) {
            Result.failure(e)
        }
    }
}
