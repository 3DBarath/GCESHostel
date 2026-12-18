package com.barath.gceshostel.data.cloud


import com.barath.common.dto.*
import retrofit2.http.*

interface ApiService {
    // Room number for the open academic period (see RoomRepository)
    @GET("/api/student/room")
    suspend fun getMyRoom(): ApiResponse<com.barath.gceshostel.data.model.room.RoomStatusDto>

    @PUT("/api/student/room")
    suspend fun submitRoom(@Body request: com.barath.gceshostel.data.model.room.RoomSubmitDto): ApiResponse<com.barath.gceshostel.data.model.room.RoomStatusDto>

    // The student's mobile number (see StudentContactRepository)
    @GET("/api/student/contact")
    suspend fun getMyContact(): ApiResponse<com.barath.gceshostel.data.model.contact.StudentContactDto>

    @PUT("/api/student/contact")
    suspend fun updateMyContact(@Body request: com.barath.gceshostel.data.model.contact.PhoneRequestDto): ApiResponse<com.barath.gceshostel.data.model.contact.StudentContactDto>

    // Mess Reduction for students (see MessReductionRepository). The server answers for the signed-in student.
    @GET("/api/mess-reduction/overview")
    suspend fun getMessReductionOverview(): ApiResponse<com.barath.gceshostel.data.model.messreduction.MrOverviewDto>

    @POST("/api/mess-reduction/profile")
    suspend fun completeMessReductionProfile(@Body body: com.barath.gceshostel.data.model.messreduction.MrProfileDto): ApiResponse<kotlinx.serialization.json.JsonElement>

    @POST("/api/mess-reduction/requests")
    suspend fun submitMessReduction(@Body body: com.barath.gceshostel.data.model.messreduction.MrRequestDto): ApiResponse<com.barath.gceshostel.data.model.messreduction.MrFormDto>

    @GET("/api/mess-reduction/requests/{formId}")
    suspend fun getMessReductionDetail(@Path("formId") formId: Long): ApiResponse<com.barath.gceshostel.data.model.messreduction.MrDetailDto>

    @POST("/api/mess-reduction/requests/{formId}/resubmit")
    suspend fun resubmitMessReduction(@Path("formId") formId: Long, @Body body: com.barath.gceshostel.data.model.messreduction.MrRequestDto): ApiResponse<com.barath.gceshostel.data.model.messreduction.MrFormDto>

    @DELETE("/api/mess-reduction/requests/{formId}")
    suspend fun deleteMessReduction(@Path("formId") formId: Long): ApiResponse<kotlinx.serialization.json.JsonElement>

    @POST("/api/mess-reduction/extra-submission")
    suspend fun requestMessReductionExtra(@Body body: com.barath.gceshostel.data.model.messreduction.MrExtraDto): ApiResponse<kotlinx.serialization.json.JsonElement>

    // The signed-in account's notification inbox
    @GET("/api/me/notifications")
    suspend fun getInbox(@Query("page") page: Int, @Query("size") size: Int): ApiResponse<com.barath.gceshostel.data.model.room.InboxPageDto>

    @GET("/api/me/notifications/unread-count")
    suspend fun getUnreadCount(): ApiResponse<com.barath.gceshostel.data.model.room.UnreadCountDto>

    @POST("/api/me/notifications/{id}/read")
    suspend fun markNotificationRead(@Path("id") id: Long): ApiResponse<com.barath.gceshostel.data.model.room.UnreadCountDto>

    @POST("/api/me/notifications/read-all")
    suspend fun markAllNotificationsRead(): ApiResponse<com.barath.gceshostel.data.model.room.UnreadCountDto>

    @POST("/api/login")
    suspend fun login(
        @Body request: LoginRequest
    ): AuthResponse

    @POST("/api/auth/refresh")
    suspend fun refreshToken(@Body request: RefreshTokenRequest): AuthResponse

    @POST("/api/auth/logout")
    suspend fun logout(): AuthResponse

    /** What first-time setup asks for: staff choose no gender (the hostel office set it). */
    @GET("/api/auth/onboarding/form")
    suspend fun onboardingForm(
        @Header("Authorization") token: String
    ): com.barath.common.dto.OnboardingForm

    @POST("/api/auth/onboarding/complete")
    suspend fun completeOnboarding(
        @Header("Authorization") token: String,
        @Body request: OnboardingRequest
    ): OnboardingResponse

    @POST("/api/auth/sso-ticket")
    suspend fun createSsoTicket(): ApiResponse<String>

    @POST("/api/auth/forgot-password")
    suspend fun forgotPassword(
        @Body request: ForgotPasswordRequest
    ): AuthResponse

    @POST("/api/auth/reset-password")
    suspend fun resetPassword(
        @Body request: ResetPasswordRequest
    ): AuthResponse

    @POST("/api/update_attendance")
    suspend fun updateAttendance(
        @Body request: AttendanceRequest
    ): MessageResponse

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
        @Query("filterYear") filterYear: Int?,
        @Query("filterRole") filterRole: String?,
        @Query("page") page: Int? = null,
        @Query("size") size: Int? = null
    ): ApiResponse<ManagedStudentsResponse>

    @GET("/api/departments")
    suspend fun getDepartments(): ApiResponse<List<DepartmentDTO>>

    @POST("/api/menu/weekly")
    suspend fun updateWeeklyMenu(@Body request: WeeklyMenuUpdateRequest): ApiResponse<String>

    @GET("/api/menu/weekly")
    suspend fun getWeeklyMenu(): ApiResponse<List<WeeklyMenuDto>>

    @GET("/api/menu/version")
    suspend fun getMenuVersion(): ApiResponse<Int>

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

    @GET("/api/smart/stats/history")
    suspend fun getFoodStatsForDate(@Query("date") date: String): DailyMessStatsDto

    @GET("/api/smart/wastage")
    suspend fun getWastage(@Query("date") date: String): MessWastageDto

    @PUT("/api/smart/wastage")
    suspend fun saveWastage(@Body request: MessWastageRequest): MessWastageDto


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

    @GET("/api/user/my-audit-logs")
    suspend fun getMyAuditLogs(): ApiResponse<List<AdminLogEntryDTO>>

    @DELETE("/api/user/my-audit-logs/{logId}")
    suspend fun clearMyAuditLog(@Path("logId") logId: Long): ApiResponse<String>

    @GET("/api/tokens/available")
    suspend fun getAvailableTokens(@Query("date") date: String): ApiResponse<AvailableTokensResponse>

    @GET("/api/tokens/version")
    suspend fun getTokenVersion(): ApiResponse<Int>

    @GET("/api/tokens/weekly")
    suspend fun getWeeklyTokens(): ApiResponse<AvailableTokensResponse>

    @POST("/api/admin/tokens/{id}/toggle-halt")
    suspend fun toggleHaltToken(
        @Path("id") tokenId: Long,
        @Query("halted") halted: Boolean
    ): MessageResponse

    @PUT("/api/admin/tokens/{id}/closing-time")
    suspend fun updateTokenClosingTime(
        @Path("id") tokenId: Long,
        @Body request: com.barath.common.dto.UpdateTokenClosingRequest
    ): ApiResponse<String>

    /** Whether attendance, tokens and meals are closed today by an approved mess reduction. */
    @GET("/api/student/mess-reduction-lock")
    suspend fun getMessReductionLock(): ApiResponse<MessReductionLock>

    /** The student's own tokens month by month, split by token type. */
    @GET("/api/student/tokens/history")
    suspend fun getMyTokenHistory(@Query("months") months: Int = 12): ApiResponse<List<TokenHistoryMonth>>

    @GET("/api/tokens/stats")
    suspend fun getTokenStats(
        @Query("date") date: String?
    ): ApiResponse<TokenStatsResponse>

    @POST("/api/announcement")
    suspend fun createAnnouncement(@Body request: AnnouncementRequest): ApiResponse<String>

    @GET("/api/announcement")
    suspend fun getAnnouncements(): ApiResponse<AnnouncementPagedResponse>

    @GET("/api/announcement/paged")
    suspend fun getAnnouncementsPaged(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20
    ): ApiResponse<AnnouncementPagedResponse>

    @POST("/api/admin/manage/add")
    suspend fun addSkeletonUser(
        @Body request: AddSkeletonUserRequest
    ): ApiResponse<String>

    @POST("/api/admin/manage/add-single")
    suspend fun addSingleStudent(
        @Body request: AddSingleStudentRequest
    ): ApiResponse<String>

    @POST("/api/admin/manage/add-bundle")
    suspend fun addBundleUser(
        @Body request: BundleAddRequest
    ): ApiResponse<String>

    @DELETE("/api/admin/manage/remove/{regno}")
    suspend fun removeStudent(
        @Path("regno") regno: String
    ): ApiResponse<String>

    @PUT("/api/admin/manage/students/promote-year")
    suspend fun promoteStudents(
        @Body request: PromoteYearRequest
    ): ApiResponse<String>

    @HTTP(method = "DELETE", path = "/api/admin/manage/students/bulk", hasBody = true)
    suspend fun bulkDeleteStudents(
        @Body request: BulkDeleteRequest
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
        @Body request: UpdateStudentRequest
    ): ApiResponse<String>


    @PUT("/api/admin/roles/update")
    suspend fun updateRole(
        @Header("Authorization") token: String,
        @Body request: com.barath.gceshostel.data.model.RoleUpdateRequest
    ): retrofit2.Response<Unit>

    @POST("/api/admin/manage/complete-profile")
    suspend fun completeProfile(
        @Body request: CompleteProfileRequest
    ): ApiResponse<String>

    @GET("/api/admin/manage/profile-status/{userId}")
    suspend fun getProfileStatus(
        @Path("userId") userId: String
    ): ApiResponse<Boolean>

    @POST("/api/admin/manage/transfer-access")
    suspend fun transferAdminAccess(
        @Body request: TransferAdminAccessRequest
    ): ApiResponse<String>


    @GET("/api/admin/manage/student/{id}/details")
    suspend fun getStudentDetails(
        @Path("id") studentId: String
    ): ApiResponse<StudentDetailsDTO>

    @POST("/api/admin/manage/student/admin-edit")
    suspend fun updateStudentField(
        @Body request: AdminEditRequest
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

    @GET("/api/auth/system/status")
    suspend fun getSystemStatus(): retrofit2.Response<SystemStatusResponse>
    
    @PUT("/api/admin/system/lock")
    suspend fun updateSystemLock(
        @Body request: UpdateSystemStatusRequest
    ): ApiResponse<SystemStatusResponse>

    @GET("/api/update-config")
    suspend fun getUpdateConfig(): com.barath.gceshostel.data.model.update.UpdateConfigResponse

    @PUT("/api/admin/system/min-version")
    suspend fun updateAppMinVersion(
        @Query("minVersion") minVersion: String
    ): ApiResponse<String>

    @POST("/api/debug/trigger/snap")
    suspend fun triggerSnapshot(): ApiResponse<String>

    @GET("/api/debug/notify/{index}")
    suspend fun triggerReminder(
        @Path("index") index: Int
    ): ApiResponse<String>

    @GET("/api/admin/monitor/metrics")
    suspend fun getMonitorMetrics(): ApiResponse<MonitorResponse>

    @DELETE("/api/admin/monitor/metrics")
    suspend fun resetMonitorMetrics(): ApiResponse<String>

    @GET("/api/admin/monitor/metrics/slowest")
    suspend fun getSlowestEndpoints(
        @Query("topN") topN: Int = 10
    ): ApiResponse<List<EndpointMetricSummary>>

    @GET("/api/admin/monitor/sync")
    suspend fun getSyncStatus(@Query("full") full: Boolean = false): ApiResponse<SyncDashboardResponse>

    @GET("/api/admin/monitor/sync/deep")
    suspend fun getSyncDeepStatus(): ApiResponse<kotlinx.serialization.json.JsonObject>

    @POST("/api/admin/monitor/sync/trigger")
    suspend fun triggerSync(): ApiResponse<SyncRunResultDto>

    @POST("/api/admin/monitor/sync/repair")
    suspend fun repairSync(): ApiResponse<kotlinx.serialization.json.JsonObject>

    @POST("/api/admin/monitor/sync/hard")
    suspend fun hardSync(
        @Query("direction") direction: String,
        @Query("confirm") confirm: String
    ): ApiResponse<kotlinx.serialization.json.JsonObject>

    @GET("/api/admin/monitor/sync/hard/status")
    suspend fun hardStatus(): ApiResponse<kotlinx.serialization.json.JsonObject>

    @GET("/api/complaints/student/my-complaints")
    suspend fun getMyComplaints(
        @Query("type") type: com.barath.common.data.ComplaintType? = null,
        @Query("status") status: String? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20
    ): ComplaintPagedResponse

    @GET("/api/complaints/student/peer")
    suspend fun getPeerComplaints(
        @Query("type") type: com.barath.common.data.ComplaintType? = null,
        @Query("status") status: String? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20
    ): ComplaintPagedResponse

    @POST("/api/complaints/student/create")
    suspend fun createComplaint(
        @Body request: CreateComplaintRequest
    ): ComplaintActionResponse

    @PUT("/api/complaints/student/{id}/resolve")
    suspend fun resolveMyComplaint(
        @Path("id") id: Long
    ): ComplaintActionResponse

    @DELETE("/api/complaints/student/{id}")
    suspend fun withdrawComplaint(
        @Path("id") id: Long
    ): ComplaintActionResponse

    @GET("/api/complaints/admin/all")
    suspend fun getAllComplaints(
        @Query("type") type: com.barath.common.data.ComplaintType? = null,
        @Query("status") status: String? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20
    ): ComplaintPagedResponse

    @PUT("/api/complaints/admin/update-status")
    suspend fun updateComplaintStatus(
        @Body request: UpdateComplaintStatusRequest
    ): ComplaintActionResponse
}