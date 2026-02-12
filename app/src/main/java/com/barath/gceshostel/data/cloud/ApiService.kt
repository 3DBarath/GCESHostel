package com.barath.gceshostel.data.cloud


import com.barath.common.dto.*
import retrofit2.http.*

interface ApiService {
    @POST("/api/login")
    suspend fun login(
        @Body request: LoginRequest
    ): AuthResponse

    @POST("/api/auth/refresh")
    suspend fun refreshToken(@Body request: RefreshTokenRequest): AuthResponse

    @POST("/api/auth/logout")
    suspend fun logout(): AuthResponse

    @POST("/api/auth/onboarding/complete")
    suspend fun completeOnboarding(
        @Header("Authorization") token: String,
        @Body request: OnboardingRequest
    ): AuthResponse

    @POST("/api/update_attendance")
    suspend fun updateAttendance(
        @Body request: AttendanceRequest
    ): MessageResponse

    //    @POST("/api/update_egg")
//    suspend fun updateEgg(
//        @Body tokenRequest: TokenRequest
//    ): MessageResponse
//
//    @POST("/api/update_chicken")
//    suspend fun updateChicken(
//        @Body tokenRequest: TokenRequest
//    ): MessageResponse
    @POST("/api/update_token")
    suspend fun updateToken(
        @Body tokenRequest: TokenRequest
    ): MessageResponse

    @POST("/api/get_attendance")
    suspend fun getAttendance(): ViewAttendanceResponse

    @POST("/api/get_token_by_year_dept")
    suspend fun getTokenByYearDept(@Body viewTokenRequest: ViewTokenRequest): ViewTokenResponse

    @GET("/api/admin/manage/students")
    suspend fun getMyStudents(
        @Query("scope") scope: String?,
        @Query("filterDept") filterDept: String?,
        @Query("filterYear") filterYear: Int?
    ): ApiResponse<ManagedStudentsResponse>

    @POST("/api/menu/weekly")
    suspend fun updateWeeklyMenu(@Body request: WeeklyMenuUpdateRequest): ApiResponse<String>

    @GET("/api/menu/weekly")
    suspend fun getWeeklyMenu(): ApiResponse<List<WeeklyMenuDto>>

    @GET("/api/menu/today")
    suspend fun getTodayMenu(): ApiResponse<List<MenuResponse>>

    @GET("/api/menu/tomorrow")
    suspend fun getTomorrowMenu(): ApiResponse<List<MenuResponse>>

    @GET("/api/menu/{date}")
    suspend fun getMenuForDate(@Path("date") date: String): ApiResponse<List<MenuResponse>>

    @POST("/api/smart/weekly")
    suspend fun updateWeeklyPlan(@Body request: WeeklyDietPlanRequest): String

    @GET("/api/smart/weekly/{userId}")
    suspend fun getWeeklyPlan(@Path("userId") userId: String): WeeklyDietPlanRequest

    @GET("/api/smart/next-day/{userId}")
    suspend fun getNextDayStatus(@Path("userId") userId: String): DailyStatusResponse

    @POST("/api/smart/next-day")
    suspend fun updateNextDayStatus(@Body request: DailyStatusRequest): DailyStatusResponse

    @GET("/api/smart/stats/tomorrow")
    suspend fun getTomorrowStats(): DailyMessStatsDto

    // Review Endpoints
    @POST("/api/reviews")
    suspend fun submitReview(@Body request: ReviewRequest): ApiResponse<String>

    @GET("/api/reviews/stats")
    suspend fun getReviewStats(
        @Query("date") date: String,
        @Query("mealTime") mealTime: String
    ): ApiResponse<ReviewSummary>

    @GET("/api/reviews/analytics")
    suspend fun getAnalytics(): ApiResponse<List<FoodAnalyticsDTO>>

    @GET("/api/reviews/stats/today")
    suspend fun getTodayReviewStats(): ApiResponse<DailyReviewStats>

    @POST("/api/reviews/analytics/admin")
    suspend fun getAdminAnalytics(@Body request: DateRangeRequest): ApiResponse<AdminAnalyticsDTO>


    @GET("/api/user/me")
    suspend fun getProfile(): ApiResponse<com.barath.common.data.User>

    @POST("/api/user/fcm-token")
    suspend fun updateFcmToken(@Body request: FcmTokenRequest): ApiResponse<String>

    @GET("/api/tokens/available")
    suspend fun getAvailableTokens(@Query("date") date: String): ApiResponse<AvailableTokensResponse>

    @GET("/api/tokens/weekly")
    suspend fun getWeeklyTokens(): ApiResponse<AvailableTokensResponse>

    @POST("/api/announcement")
    suspend fun createAnnouncement(@Body request: com.barath.common.dto.AnnouncementRequest): ApiResponse<String>

    @GET("/api/announcement")
    suspend fun getAnnouncements(): ApiResponse<List<com.barath.common.dto.AnnouncementResponse>>

    // Admin Endpoints
    @POST("/api/admin/manage/add")
    suspend fun addSkeletonUser(
        @Body request: com.barath.common.dto.AddSkeletonUserRequest
    ): ApiResponse<String>

    @POST("/api/admin/manage/add-single")
    suspend fun addSingleStudent(
        @Body request: com.barath.common.dto.AddSingleStudentRequest
    ): ApiResponse<String>

    @POST("/api/admin/manage/add-bundle")
    suspend fun addBundleUser(
        @Body request: com.barath.common.dto.BundleAddRequest
    ): ApiResponse<String>

    @DELETE("/api/admin/manage/remove/{regno}")
    suspend fun removeStudent(
        @Path("regno") regno: String
    ): ApiResponse<String>

    @PUT("/api/admin/manage/students/promote-year")
    suspend fun promoteStudents(
        @Body request: com.barath.common.dto.PromoteYearRequest
    ): ApiResponse<String>

    // Standard Retrofit @DELETE does not support Body. usage of @HTTP(method = "DELETE", path = "...", hasBody = true) is needed.
    @HTTP(method = "DELETE", path = "/api/admin/manage/students/bulk", hasBody = true)
    suspend fun bulkDeleteStudents(
        @Body request: com.barath.common.dto.BulkDeleteRequest
    ): ApiResponse<String>

    @GET("/api/admin/manage/students/counts")
    suspend fun getStudentCounts(
        @Query("dept") dept: String?
    ): ApiResponse<StudentCountResponse>

    @HTTP(method = "DELETE", path = "/api/admin/manage/students/final-year", hasBody = true)
    suspend fun deleteFinalYearStudents(
        @Body request: DeleteFinalYearRequest
    ): ApiResponse<String>

    @POST("/api/admin/manage/students/promote-cascade")
    suspend fun promoteCascade(
        @Body request: CascadePromoteRequest
    ): ApiResponse<String>

    @GET("/api/admin/manage/search")
    suspend fun searchStudents(
        @Query("query") query: String
    ): ApiResponse<ManagedStudentsResponse>

    @PUT("/api/admin/manage/student/update")
    suspend fun updateStudentDetails(
        @Body request: com.barath.common.dto.UpdateStudentRequest
    ): ApiResponse<String>


    @PUT("/api/admin/roles/update")
    suspend fun updateRole(
        @Header("Authorization") token: String,
        @Body request: com.barath.gceshostel.data.model.RoleUpdateRequest
    ): ApiResponse<String>

    @POST("/api/admin/profile/complete")
    suspend fun completeProfile(
        @Body request: com.barath.common.dto.CompleteProfileRequest
    ): ApiResponse<String>

    @GET("/api/admin/profile/status/{userId}")
    suspend fun getProfileStatus(
        @Path("userId") userId: String
    ): ApiResponse<Boolean>

    @POST("/api/admin/manage/transfer-access")
    suspend fun transferAdminAccess(
        @Body request: com.barath.common.dto.TransferAdminAccessRequest
    ): ApiResponse<String>

    // New endpoints for student details and admin edits
    @GET("/api/admin/manage/student/{id}/details")
    suspend fun getStudentDetails(
        @Path("id") studentId: String
    ): ApiResponse<StudentDetailsDTO>

    @POST("/api/admin/manage/student/admin-edit")
    suspend fun updateStudentField(
        @Body request: com.barath.common.dto.AdminEditRequest
    ): ApiResponse<String>

    @GET("/api/admin/manage/student/{id}/admin-logs")
    suspend fun getAdminLogs(
        @Path("id") studentId: String
    ): ApiResponse<List<AdminLogEntryDTO>>

    @DELETE("/api/admin/manage/student/admin-logs/{logId}")
    suspend fun clearAdminLog(
        @Path("logId") logId: Long
    ): ApiResponse<String>

    @POST("/api/admin/manage/toggle-user-status")
    suspend fun toggleUserStatus(
        @Body request: ToggleUserStatusRequest
    ): ApiResponse<ToggleUserStatusResponse>

    @POST("/api/admin/manage/disable-class")
    suspend fun disableClass(
        @Body request: DisableClassRequest
    ): ApiResponse<BulkDisableResponse>

    @POST("/api/admin/manage/disable-year")
    suspend fun disableYear(
        @Body request: DisableYearRequest
    ): ApiResponse<BulkDisableResponse>


}