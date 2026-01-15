package com.barath.gceshostel.data.repository

import com.barath.common.dto.LoginRequest
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.domain.data.User
import com.barath.gceshostel.domain.repository.AuthRepository
import com.barath.gceshostel.utils.Resource

class AuthRepositoryImpl(private val apiService: ApiService) : AuthRepository {
    override suspend fun login(
        id: String,
        password: String
    ): Resource<User> {

        try {
            val user = apiService.login(LoginRequest(id, password))
            return Resource.Success(user)
        } catch (e: Exception) {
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