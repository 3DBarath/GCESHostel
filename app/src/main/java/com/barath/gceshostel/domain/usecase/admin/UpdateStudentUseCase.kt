package com.barath.gceshostel.domain.usecase.admin

import com.barath.common.data.AdminLevel
import com.barath.common.dto.DailyStatusRequest
import com.barath.common.dto.WeeklyDietPlanRequest
import com.barath.gceshostel.domain.repository.AdminRepository
import javax.inject.Inject

class UpdateStudentUseCase @Inject constructor(
    private val adminRepository: AdminRepository
) {
    suspend fun updateStudent(
        targetId: String,
        newYear: Int? = null,
        newDept: String? = null,
        newGender: String? = null
    ): Result<String> {
        return adminRepository.updateStudent(targetId, newYear, newDept, newGender)
    }

    suspend fun updateUserRole(targetUserId: String, newRole: AdminLevel): Result<Unit> {
        return adminRepository.updateUserRole(targetUserId, newRole)
    }

    suspend fun updateStudentAttendance(targetUserId: String, attendance: Boolean): Result<String> {
        return adminRepository.updateStudentAttendance(targetUserId, attendance)
    }

    suspend fun updateStudentWeeklyPlan(
        targetUserId: String,
        weeklyPlan: WeeklyDietPlanRequest
    ): Result<String> {
        return adminRepository.updateStudentWeeklyPlan(targetUserId, weeklyPlan)
    }

    suspend fun updateStudentNextDayMeals(
        targetUserId: String,
        nextDayMeals: DailyStatusRequest
    ): Result<String> {
        return adminRepository.updateStudentNextDayMeals(targetUserId, nextDayMeals)
    }

    suspend fun toggleUserStatus(
        userId: String,
        enabled: Boolean,
        disableOption: com.barath.common.dto.DisableOption?,
        customDate: String?,
        reason: String?
    ): Result<com.barath.common.dto.ToggleUserStatusResponse> {
        return adminRepository.toggleUserStatus(userId, enabled, disableOption, customDate, reason)
    }
}
