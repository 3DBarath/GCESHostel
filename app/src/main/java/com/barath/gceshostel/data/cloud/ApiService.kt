package com.barath.gceshostel.data.cloud


import com.barath.common.dto.*
import retrofit2.http.*

interface ApiService {
    @POST("api/login")
    suspend fun login(
        @Body request: LoginRequest
    ): AuthResponse

    @POST("api/auth/onboarding/complete")
    suspend fun completeOnboarding(
        @Header("Authorization") token: String,
        @Body request: OnboardingRequest
    ): AuthResponse

    @POST("api/update_attendance")
    suspend fun updateAttendance(
        @Body request: AttendanceRequest
    ): MessageResponse

//    @POST("api/update_egg")
//    suspend fun updateEgg(
//        @Body tokenRequest: TokenRequest
//    ): MessageResponse
//
//    @POST("api/update_chicken")
//    suspend fun updateChicken(
//        @Body tokenRequest: TokenRequest
//    ): MessageResponse
    @POST("api/update_token")
    suspend fun updateToken(
        @Body tokenRequest: TokenRequest
    ): MessageResponse

    @POST("api/get_attendance")
    suspend fun getAttendance(): ViewAttendanceResponse

    @POST("api/get_token_by_year_dept")
    suspend fun getTokenByYearDept(@Body viewTokenRequest: ViewTokenRequest): ViewTokenResponse

    @POST("api/menu/weekly")
    suspend fun updateWeeklyMenu(@Body request: WeeklyMenuUpdateRequest): ApiResponse<String>

    @GET("api/menu/weekly")
    suspend fun getWeeklyMenu(): ApiResponse<List<WeeklyMenuDto>>

    @GET("api/menu/today")
    suspend fun getTodayMenu(): ApiResponse<List<MenuResponse>>

    @GET("api/menu/tomorrow")
    suspend fun getTomorrowMenu(): ApiResponse<List<MenuResponse>>

    @GET("api/menu/{date}")
    suspend fun getMenuForDate(@Path("date") date: String): ApiResponse<List<MenuResponse>>

    @POST("api/smart/weekly")
    suspend fun updateWeeklyPlan(@Body request: WeeklyDietPlanRequest): String

    @GET("api/smart/weekly/{userId}")
    suspend fun getWeeklyPlan(@Path("userId") userId: String): WeeklyDietPlanRequest

    @GET("api/smart/next-day/{userId}")
    suspend fun getNextDayStatus(@Path("userId") userId: String): DailyStatusResponse

    @POST("api/smart/next-day")
    suspend fun updateNextDayStatus(@Body request: DailyStatusRequest): DailyStatusResponse

    @GET("api/smart/stats/tomorrow")
    suspend fun getTomorrowStats(): DailyMessStatsDto

    // Review Endpoints
    @POST("api/reviews")
    suspend fun submitReview(@Body request: ReviewRequest): ApiResponse<String>

    @GET("api/reviews/stats")
    suspend fun getReviewStats(
        @Query("date") date: String,
        @Query("mealTime") mealTime: String
    ): ApiResponse<ReviewSummary>

    @GET("api/reviews/analytics")
    suspend fun getAnalytics(): ApiResponse<List<FoodAnalyticsDTO>>

    @GET("api/reviews/stats/today")
    suspend fun getTodayReviewStats(): ApiResponse<DailyReviewStats>

    @POST("api/reviews/analytics/admin")
    suspend fun getAdminAnalytics(@Body request: DateRangeRequest): ApiResponse<AdminAnalyticsDTO>


    @POST("api/user/fcm-token")
    suspend fun updateFcmToken(@Body request: FcmTokenRequest): ApiResponse<String>

    @GET("api/tokens/available")
    suspend fun getAvailableTokens(@Query("date") date: String): ApiResponse<AvailableTokensResponse>

    @GET("api/tokens/weekly")
    suspend fun getWeeklyTokens(): ApiResponse<AvailableTokensResponse>

    @POST("api/announcement")
    suspend fun createAnnouncement(@Body request: com.barath.common.dto.AnnouncementRequest): ApiResponse<String>

    @GET("api/announcement")
    suspend fun getAnnouncements(): ApiResponse<List<com.barath.common.dto.AnnouncementResponse>>
}