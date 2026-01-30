package com.barath.gceshostel.data.cloud


import com.barath.common.dto.*
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

interface ApiService {
    @POST("api/login")
    suspend fun login(
        @Body request: LoginRequest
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

    @GET("api/menu/{date}")
    suspend fun getMenuForDate(@Path("date") date: String): ApiResponse<List<MenuResponse>>

    @GET("api/menu/tomorrow")
    suspend fun getTomorrowMenu(): ApiResponse<List<MenuResponse>>

    @POST("api/smart/weekly")
    suspend fun updateWeeklyPlan(@Body request: WeeklyDietPlanRequest): String

    @GET("api/smart/weekly/{userId}")
    suspend fun getWeeklyPlan(@Path("userId") userId: String): WeeklyDietPlanRequest

    @GET("api/smart/next-day/{userId}")
    suspend fun getNextDayStatus(@Path("userId") userId: String): DailyStatusResponse

    @POST("api/smart/next-day")
    suspend fun updateNextDayStatus(@Body request: DailyStatusRequest): DailyStatusResponse
}