package com.barath.gceshostel.domain.usecase.admin

import com.barath.common.dto.ManagedStudentsResponse
import com.barath.gceshostel.domain.repository.AdminRepository
import javax.inject.Inject

class SearchStudentsUseCase @Inject constructor(
    private val adminRepository: AdminRepository
) {
    suspend operator fun invoke(query: String): Result<ManagedStudentsResponse> {
        return adminRepository.searchStudents(query)
    }
}
