package com.barath.gceshostel.domain.repository

import com.barath.common.data.AdminLevel
import com.barath.common.dto.ManagedStudentsResponse

interface AdminRepository {
    suspend fun getMyStudents(
        scope: String? = null,
        filterDept: String? = null,
        filterYear: Int? = null
    ): Result<ManagedStudentsResponse>

    suspend fun addSkeletonUser(regno: String): Result<String>
    suspend fun addBundleUser(
        startRegNo: String,
        endRegNo: String,
        dept: String,
        year: Int,
        gender: String
    ): Result<String>

    suspend fun removeStudent(regno: String): Result<String>
    suspend fun updateUserRole(targetUserId: String, newRole: AdminLevel): Result<Unit>
    suspend fun promoteStudents(fromYear: Int, toYear: Int, dept: String? = null): Result<String>
    suspend fun bulkDeleteStudents(
        year: Int? = null,
        dept: String? = null,
        regnos: List<String>? = null
    ): Result<String>

    suspend fun searchStudents(query: String): Result<ManagedStudentsResponse>
    suspend fun updateStudent(
        targetId: String,
        newYear: Int? = null,
        newDept: String? = null,
        newGender: String? = null
    ): Result<String>
}
