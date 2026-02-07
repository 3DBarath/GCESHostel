package com.barath.gceshostel.data.api

import com.barath.common.dto.AddSkeletonUserRequest
import com.barath.common.dto.ApiResponse
import com.barath.common.dto.CompleteProfileRequest
import com.barath.common.dto.ManagedStudentsResponse
import retrofit2.http.*

/**
 * API interface for admin/class representative user management operations
 */
interface AdminApi {

    @GET("api/admin/manage/students")
    suspend fun getMyStudents(
        @Query("userId") userId: String,
        @Query("filterDept") filterDept: String? = null,
        @Query("filterYear") filterYear: Int? = null
    ): ApiResponse<ManagedStudentsResponse>

    @POST("api/admin/manage/add")
    suspend fun addSkeletonUser(
        @Query("headUserId") headUserId: String,
        @Body request: AddSkeletonUserRequest
    ): ApiResponse<String>

    @POST("api/admin/manage/add-bundle")
    suspend fun addBundleUser(
        @Body request: com.barath.common.dto.BundleAddRequest
    ): ApiResponse<String>

    @DELETE("api/admin/manage/remove/{regno}")
    suspend fun removeStudent(
        @Path("regno") regno: String,
        @Query("headUserId") headUserId: String
    ): ApiResponse<String>

    @POST("api/admin/manage/complete-profile")
    suspend fun completeProfile(
        @Body request: CompleteProfileRequest
    ): ApiResponse<String>

    @GET("api/admin/manage/profile-status/{userId}")
    suspend fun getProfileStatus(
        @Path("userId") userId: String
    ): ApiResponse<Boolean>

    @PUT("api/admin/manage/students/promote-year")
    suspend fun promoteYear(
        @Body request: com.barath.common.dto.PromoteYearRequest
    ): ApiResponse<String>

    @DELETE("api/admin/manage/students/bulk")
    suspend fun bulkDelete(
        @Body request: com.barath.common.dto.BulkDeleteRequest
    ): ApiResponse<String>
}
