package com.barath.gceshostel.data.cloud

import com.barath.common.data.User
import com.barath.common.dto.LoginRequest
import retrofit2.http.Body
import retrofit2.http.POST

interface ApiService {
    @POST("api/login")
    suspend fun login(
        @Body request: LoginRequest
    ): User
}