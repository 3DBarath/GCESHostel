package com.barath.gceshostel.data.cloud

import com.barath.common.data.User
import com.barath.common.dto.AttendanceRequest
import com.barath.common.dto.LoginRequest
import com.barath.common.dto.MessageResponse
import retrofit2.http.Body
import retrofit2.http.POST

interface ApiService {
    @POST("api/login")
    suspend fun login(
        @Body request: LoginRequest
    ): User

    @POST("api/update_attendance")
    suspend fun update_attendance(
        @Body request: AttendanceRequest
    ): MessageResponse
}