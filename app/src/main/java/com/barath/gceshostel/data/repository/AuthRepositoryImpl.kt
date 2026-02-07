package com.barath.gceshostel.data.repository

import android.util.Log.e
import com.barath.common.data.User
import com.barath.common.dto.LoginRequest
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.domain.repository.AuthRepository

class AuthRepositoryImpl(private val apiService: ApiService) : AuthRepository {
    override suspend fun login(
        id: String,
        password: String,
        fcmToken: String?
    ): Result<Pair<User, String?>> {

        try {
            val request = LoginRequest(id = id, password = password, fcmToken = fcmToken)
            val response = apiService.login(request = request)
            return if (response.success) {
                Result.success(Pair(response.user!!, response.token))
            } else {
                Result.failure(IllegalArgumentException(response.message ?: "Failed bro"))
            }
        } catch (e: Exception) {
            e("Login", e.message.toString())
            return Result.failure(IllegalArgumentException("Login Exception: " + "\uD83D\uDCA5 ${e.message.toString()}"))
        }
//
//        if (id in listOf("23cs512") && password == ".") {
//            return Resource.Success(
//                Student(
//                    id = "23cs512",
//                    name = "Barath",
//                    dept = "CSE",
//                    year = 3,
//                    gender = Gender.MALE,
//                    attendance = true
//                )
//            )
//        } else if (id == "admin" && password == ".") {
//            return Resource.Success(
//                Admin(
//                    id = "23cs512",
//                    name = "Barath",
//                    dept = "CSE",
//                    year = 3,
//                    gender = Gender.MALE,
//                    attendance = true,
//                    level = AdminLevel.HEAD
//                )
//            )
//        }
//        return Resource.Failure("Invalid Username or Password")
    }

    /**
     * Sync FCM token with backend.
     * Called on app startup to ensure the server has the latest token.
     */
    override suspend fun syncFcmToken(userId: String, fcmToken: String): Result<Unit> {
        return try {
            val request = com.barath.common.dto.FcmTokenRequest(userId, fcmToken)
            apiService.updateFcmToken(request)
            Result.success(Unit)
        } catch (e: Exception) {
            e("AuthRepository", "Failed to sync FCM token: ${e.message}")
            Result.failure(e)
        }
    }
}