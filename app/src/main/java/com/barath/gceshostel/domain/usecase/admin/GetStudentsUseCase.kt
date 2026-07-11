package com.barath.gceshostel.domain.usecase.admin

import com.barath.common.dto.ManagedStudentsResponse
import com.barath.gceshostel.domain.repository.AdminRepository
import javax.inject.Inject

class GetStudentsUseCase @Inject constructor(
    private val adminRepository: AdminRepository
) {
    suspend operator fun invoke(
        scope: String? = null,
        filterDept: String? = null,
        filterYear: Int? = null,
        filterRole: String? = null,
        page: Int? = null,
        size: Int? = null,
        forceRefresh: Boolean = false
    ): Result<ManagedStudentsResponse> {
        return adminRepository.getMyStudents(scope, filterDept, filterYear, filterRole, page, size, forceRefresh)
    }
}
