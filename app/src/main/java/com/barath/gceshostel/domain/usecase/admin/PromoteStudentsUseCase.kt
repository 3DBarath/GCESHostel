package com.barath.gceshostel.domain.usecase.admin

import com.barath.common.dto.StudentCountResponse
import com.barath.gceshostel.domain.repository.AdminRepository
import javax.inject.Inject

class PromoteStudentsUseCase @Inject constructor(
    private val adminRepository: AdminRepository
) {
    suspend fun promoteStudents(fromYear: Int, toYear: Int, dept: String? = null): Result<String> {
        return adminRepository.promoteStudents(fromYear, toYear, dept)
    }

    suspend fun promoteCascade(dept: String? = null, confirmation: String, academicYear: String? = null): Result<String> {
        return adminRepository.promoteCascade(dept, confirmation, academicYear)
    }

    suspend fun deleteFinalYearStudents(dept: String? = null, confirmation: String): Result<String> {
        return adminRepository.deleteFinalYearStudents(dept, confirmation)
    }

    suspend fun getStudentCounts(dept: String? = null): Result<StudentCountResponse> {
        return adminRepository.getStudentCounts(dept)
    }
}
