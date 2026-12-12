package com.barath.gceshostel.domain.usecase.admin

import com.barath.common.dto.BulkDisableResponse
import com.barath.common.dto.DisableOption
import com.barath.gceshostel.domain.model.ExitInput
import com.barath.gceshostel.domain.repository.AdminRepository
import javax.inject.Inject

class BulkActionUseCase @Inject constructor(
    private val adminRepository: AdminRepository
) {
    suspend fun bulkDeleteStudents(
        year: Int? = null,
        dept: String? = null,
        regnos: List<String>? = null,
        exit: ExitInput = ExitInput()
    ): Result<String> {
        return adminRepository.bulkDeleteStudents(year, dept, regnos, exit)
    }

    suspend fun disableClass(
        dept: String,
        year: Int,
        enabled: Boolean,
        disableOption: DisableOption?,
        customDate: String?,
        reason: String?
    ): Result<BulkDisableResponse> {
        return adminRepository.disableClass(dept, year, enabled, disableOption, customDate, reason)
    }

    suspend fun disableYear(
        year: Int,
        enabled: Boolean,
        disableOption: DisableOption?,
        customDate: String?,
        reason: String?
    ): Result<BulkDisableResponse> {
        return adminRepository.disableYear(year, enabled, disableOption, customDate, reason)
    }

    suspend fun updateSystemLock(
        isAppLocked: Boolean,
        lockMessage: String?
    ): Result<com.barath.common.dto.SystemStatusResponse> {
        return adminRepository.updateSystemLock(isAppLocked, lockMessage)
    }
}
