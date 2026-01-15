package com.barath.gceshostel.data.repository

import android.util.Log
import com.barath.common.data.User
import com.barath.common.dto.LoginRequest
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.domain.repository.AuthRepository
import com.barath.gceshostel.utils.Resource

class AuthRepositoryImpl(private val apiService: ApiService) : AuthRepository {
    override suspend fun login(
        id: String,
        password: String
    ): Resource<User> {

        try {
            val request = LoginRequest(id = id, password = password)
            val user = apiService.login(request = request)
            return Resource.Success(user)
        } catch (e: Exception) {
            Log.e("Login", e.message.toString())
            return Resource.Failure("Failed ${e.message.toString()}")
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
}