package com.barath.gceshostel.data.repository

import com.barath.common.data.AdminLevel
import com.barath.common.dto.CascadePromoteRequest
import com.barath.common.dto.DeleteFinalYearRequest
import com.barath.common.dto.StudentCountResponse
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.data.model.RoleUpdateRequest
import com.barath.gceshostel.domain.repository.AdminRepository
import javax.inject.Inject

class AdminRepositoryImpl @Inject constructor(
    private val apiService: ApiService,
    private val sessionManager: SessionManager
) : AdminRepository {

    override suspend fun updateUserRole(targetUserId: String, newRole: AdminLevel): Result<Unit> {
        return try {
            val token = sessionManager.getToken() ?: return Result.failure(Exception("No token found"))
            val request = RoleUpdateRequest(targetUserId, newRole)
            val response = apiService.updateRole("Bearer $token", request)

            if (response.success) {
                Result.success(Unit)
            } else {
                Result.failure(Exception(response.message ?: "Failed to update role"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getMyStudents(
        scope: String?,
        filterDept: String?,
        filterYear: Int?
    ): Result<com.barath.common.dto.ManagedStudentsResponse> {
        return try {
            val response = apiService.getMyStudents(scope, filterDept, filterYear)
            if (response.success && response.data != null) {
                Result.success(response.data!!)
            } else {
                Result.failure(Exception(response.message ?: "Failed to fetch students"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun addSkeletonUser(regno: String): Result<String> {
        return try {
            val request = com.barath.common.dto.AddSkeletonUserRequest(regno)
            val response = apiService.addSkeletonUser(request)
            if (response.success) Result.success(
                response.message ?: "Success"
            ) else Result.failure(Exception(response.message))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun addSingleStudent(
        regno: String,
        name: String,
        dept: String,
        year: Int,
        gender: String
    ): Result<String> {
        return try {
            val request = com.barath.common.dto.AddSingleStudentRequest(regno, name, dept, year, gender)
            val response = apiService.addSingleStudent(request)
            if (response.success) Result.success(
                response.message ?: "Success"
            ) else Result.failure(Exception(response.message))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun addBundleUser(
        startRegNo: String,
        endRegNo: String,
        dept: String,
        year: Int,
        gender: String
    ): Result<String> {
        return try {
            val request = com.barath.common.dto.BundleAddRequest("IGNORED", startRegNo, endRegNo, dept, year, gender)
            val response = apiService.addBundleUser(request)
            if (response.success) Result.success(
                response.message ?: "Success"
            ) else Result.failure(Exception(response.message))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun removeStudent(regno: String): Result<String> {
        return try {
            val response = apiService.removeStudent(regno)
            if (response.success) Result.success(
                response.message ?: "Success"
            ) else Result.failure(Exception(response.message))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun promoteStudents(fromYear: Int, toYear: Int, dept: String?): Result<String> {
        return try {
            val request = com.barath.common.dto.PromoteYearRequest("IGNORED", fromYear, toYear, dept)
            val response = apiService.promoteStudents(request)
            if (response.success) Result.success(
                response.message ?: "Success"
            ) else Result.failure(Exception(response.message))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun bulkDeleteStudents(year: Int?, dept: String?, regnos: List<String>?): Result<String> {
        return try {
            val request = com.barath.common.dto.BulkDeleteRequest("IGNORED", year, dept, regnos)
            val response = apiService.bulkDeleteStudents(request)
            if (response.success) Result.success(
                response.message ?: "Success"
            ) else Result.failure(Exception(response.message))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun searchStudents(query: String): Result<com.barath.common.dto.ManagedStudentsResponse> {
        return try {
            val response = apiService.searchStudents(query)
            if (response.success && response.data != null) {
                Result.success(response.data!!)
            } else {
                Result.failure(Exception(response.message ?: "Failed to search students"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateStudent(
        targetId: String,
        newYear: Int?,
        newDept: String?,
        newGender: String?
    ): Result<String> {
        return try {
            val request = com.barath.common.dto.UpdateStudentRequest(targetId, newYear, newDept, newGender)
            val response = apiService.updateStudentDetails(request)
            if (response.success) Result.success(
                response.message ?: "Success"
            ) else Result.failure(Exception(response.message))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getStudentCounts(dept: String?): Result<StudentCountResponse> {
        return try {
            val response = apiService.getStudentCounts(dept)
            if (response.success && response.data != null) {
                Result.success(response.data!!)
            } else {
                Result.failure(Exception(response.message ?: "Failed to fetch student counts"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteFinalYearStudents(dept: String?, confirmation: String): Result<String> {
        return try {
            val request = DeleteFinalYearRequest("IGNORED", dept, confirmation)
            val response = apiService.deleteFinalYearStudents(request)
            if (response.success) Result.success(
                response.message ?: "Success"
            ) else Result.failure(Exception(response.message))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun promoteCascade(dept: String?, confirmation: String): Result<String> {
        return try {
            val request = CascadePromoteRequest("IGNORED", dept, confirmation)
            val response = apiService.promoteCascade(request)
            if (response.success) Result.success(
                response.message ?: "Success"
            ) else Result.failure(Exception(response.message))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun completeProfile(userId: String, name: String): Result<String> {
        return try {
            val request = com.barath.common.dto.CompleteProfileRequest(userId = userId, name = name)
            val response = apiService.completeProfile(request)
            if (response.success) Result.success(response.message ?: "Profile completed") else Result.failure(
                Exception(
                    response.message
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getProfileStatus(userId: String): Result<Boolean> {
        return try {
            val response = apiService.getProfileStatus(userId)
            if (response.success && response.data != null) Result.success(response.data!!) else Result.failure(
                Exception(
                    response.message
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun transferAdminAccess(targetUserId: String, confirmation: String): Result<String> {
        return try {
            val request = com.barath.common.dto.TransferAdminAccessRequest(
                currentHeadId = "IGNORED",
                targetUserId = targetUserId,
                confirmation = confirmation
            )
            val response = apiService.transferAdminAccess(request)
            if (response.success) {
                Result.success(response.message ?: "Transfer successful")
            } else {
                Result.failure(Exception(response.message))
            }
        } catch (e: Exception) {
            Result.failure(e)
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
        return try {
            val request = com.barath.common.dto.AdminEditRequest(
                targetUserId = targetUserId,
                field = com.barath.common.dto.EditField.NEXT_DAY_MEALS,
                nextDayMeals = nextDayMeals
            )
            val response = apiService.updateStudentField(request)
            if (response.success) {
                Result.success(response.message ?: "Tomorrow's plan updated")
            } else {
                Result.failure(Exception(response.message))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getAdminLogs(studentId: String): Result<List<com.barath.common.dto.AdminLogEntryDTO>> {
        return try {
            val response = apiService.getAdminLogs(studentId)
            if (response.success && response.data != null) {
                Result.success(response.data!!)
            } else {
                Result.failure(Exception(response.message ?: "Failed to fetch admin logs"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun clearAdminLog(logId: Long): Result<String> {
        return try {
            val response = apiService.clearAdminLog(logId)
            if (response.success) {
                Result.success(response.message ?: "Log cleared")
            } else {
                Result.failure(Exception(response.message))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
