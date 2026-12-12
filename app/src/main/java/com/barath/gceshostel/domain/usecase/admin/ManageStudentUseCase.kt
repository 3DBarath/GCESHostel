package com.barath.gceshostel.domain.usecase.admin

import com.barath.gceshostel.domain.model.AdmissionInput
import com.barath.gceshostel.domain.repository.AdminRepository
import javax.inject.Inject

class ManageStudentUseCase @Inject constructor(
    private val adminRepository: AdminRepository
) {
    suspend fun addSkeletonUser(regno: String, admission: AdmissionInput = AdmissionInput()): Result<String> {
        return adminRepository.addSkeletonUser(regno, admission)
    }

    suspend fun addBundleUser(
        startRegNo: String,
        endRegNo: String,
        dept: String,
        year: Int,
        gender: String,
        admission: AdmissionInput = AdmissionInput()
    ): Result<String> {
        return adminRepository.addBundleUser(startRegNo, endRegNo, dept, year, gender, admission)
    }

    suspend fun addSingleStudent(
        regno: String,
        dept: String,
        year: Int,
        gender: String,
        admission: AdmissionInput = AdmissionInput()
    ): Result<String> {
        return adminRepository.addSingleStudent(regno, dept, year, gender, admission)
    }

    suspend fun removeStudent(regno: String): Result<String> {
        return adminRepository.removeStudent(regno)
    }
}
