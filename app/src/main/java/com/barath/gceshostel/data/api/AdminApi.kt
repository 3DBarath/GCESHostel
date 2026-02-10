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
    @GET("admin/manage/students")
    suspend fun getMyStudents(
        @Query("scope") scope: String? = null,
        @Query("filterDept") filterDept: String? = null,
        @Query("filterYear") filterYear: Int? = null
    ): ApiResponse<ManagedStudentsResponse>

    @POST("admin/manage/add")
    suspend fun addSkeletonUser(@Body request: AddSkeletonUserRequest): ApiResponse<String> // No query param headUserId

    @POST("admin/manage/add-single")
    suspend fun addSingleStudent(@Body request: com.barath.common.dto.AddSingleStudentRequest): ApiResponse<String>

    @POST("admin/manage/add-bundle")
    suspend fun addBundleUser(@Body request: com.barath.common.dto.BundleAddRequest): ApiResponse<String>

    @DELETE("admin/manage/remove/{regno}")
    suspend fun removeStudent(@Path("regno") regno: String): ApiResponse<String> // No query param headUserId

    @PUT("admin/manage/students/promote-year")
    suspend fun promoteYear(@Body request: com.barath.common.dto.PromoteYearRequest): ApiResponse<String>

    @HTTP(method = "DELETE", path = "admin/manage/students/bulk", hasBody = true)
    suspend fun bulkDelete(@Body request: com.barath.common.dto.BulkDeleteRequest): ApiResponse<String>

    @GET("admin/manage/search")
    suspend fun searchStudents(@Query("query") query: String): ApiResponse<ManagedStudentsResponse>

    @PUT("admin/manage/student/update")
    suspend fun updateStudent(@Body request: com.barath.common.dto.UpdateStudentRequest): ApiResponse<String>

    @PUT("admin/manage/student/role")
    suspend fun updateUserRole(
        @Query("targetId") targetId: String,
        @Query("newRole") newRole: String
    ): ApiResponse<String>

    // Profile completion and status likely don't need auth or use common logic?
    // ProfileService usually handles these for user. AdminService handles for admin?
    // Check existing endpoints.
    @POST("admin/manage/complete-profile")
    suspend fun completeProfile(@Body request: CompleteProfileRequest): ApiResponse<String>

    @GET("admin/manage/profile-status/{userId}")
    suspend fun getProfileStatus(@Path("userId") userId: String): ApiResponse<Boolean>
}
