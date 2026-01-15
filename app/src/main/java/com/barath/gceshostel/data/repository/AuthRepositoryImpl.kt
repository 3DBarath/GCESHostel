package com.barath.gceshostel.data.repository

import com.barath.gceshostel.common.Resource
import com.barath.gceshostel.domain.data.*
import com.barath.gceshostel.domain.repository.AuthRepository

class AuthRepositoryImpl : AuthRepository {
    override fun login(
        id: String,
        password: String
    ): Resource<User> {
        if (id in listOf("23cs512") && password == ".") {
            return Resource.Success(
                Student(
                    id = "23cs512",
                    name = "Barath",
                    dept = "CSE",
                    year = 3,
                    gender = Gender.MALE,
                    attendance = true
                )
            )
        } else if (id == "admin" && password == ".") {
            return Resource.Success(
                Admin(
                    id = "23cs512",
                    name = "Barath",
                    dept = "CSE",
                    year = 3,
                    gender = Gender.MALE,
                    attendance = true,
                    level = AdminLevel.HEAD
                )
            )
        }
        return Resource.Failure("Invalid Username or Password")
    }
}