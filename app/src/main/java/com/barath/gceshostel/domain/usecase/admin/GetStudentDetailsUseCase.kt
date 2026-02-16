package com.barath.gceshostel.domain.usecase.admin

import com.barath.common.dto.StudentDetailsDTO
import com.barath.gceshostel.domain.repository.AdminRepository
import javax.inject.Inject

class GetStudentDetailsUseCase @Inject constructor(
    private val adminRepository: AdminRepository
) {
    suspend operator fun invoke(studentId: String): Result<StudentDetailsDTO> {
        return adminRepository.getStudentDetails(studentId)
    }
}
