package com.barath.gceshostel.domain.usecase.admin

import com.barath.gceshostel.domain.repository.AdminRepository
import javax.inject.Inject

class ManageStudentUseCase @Inject constructor(
    private val adminRepository: AdminRepository
) {
    suspend fun addSkeletonUser(regno: String): Result<String> {
        return adminRepository.addSkeletonUser(regno)
    }

    suspend fun addBundleUser(
        startRegNo: String,
        endRegNo: String,
        dept: String,
        year: Int,
        gender: String
    ): Result<String> {
        return adminRepository.addBundleUser(startRegNo, endRegNo, dept, year, gender)
    }

    suspend fun addSingleStudent(
        regno: String,
        name: String,
        dept: String,
        year: Int,
        gender: String
    ): Result<String> {
        return adminRepository.addSingleStudent(regno, name, dept, year, gender)
    }

    suspend fun removeStudent(regno: String): Result<String> {
        return adminRepository.removeStudent(regno)
    }
}
