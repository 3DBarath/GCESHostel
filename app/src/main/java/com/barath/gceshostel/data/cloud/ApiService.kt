package com.barath.gceshostel.data.cloud

import com.barath.common.dto.*
import retrofit2.http.Body
import retrofit2.http.POST

interface ApiService {
    @POST("api/login")
    suspend fun login(
        @Body request: LoginRequest
    ): AuthResponse

    @POST("api/update_attendance")
    suspend fun updateAttendance(
        @Body request: AttendanceRequest
    ): MessageResponse

    @POST("api/update_egg")
    suspend fun updateEgg(
        @Body tokenRequest: TokenRequest
    ): MessageResponse

    @POST("api/update_chicken")
    suspend fun updateChicken(
        @Body tokenRequest: TokenRequest
    ): MessageResponse

    @POST("api/get_attendance")
    suspend fun getAttendance(): ViewAttendanceResponse

    @POST("api/get_token_by_year_dept")
    suspend fun getTokenByYearDept(@Body viewTokenRequest: ViewTokenRequest): ViewTokenResponse
}