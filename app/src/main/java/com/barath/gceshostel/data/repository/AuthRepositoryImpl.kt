package com.barath.gceshostel.data.repository

import com.barath.gceshostel.common.Resource
import com.barath.gceshostel.domain.data.*
import com.barath.gceshostel.domain.repository.AuthRepository

class AuthRepositoryImpl : AuthRepository {
    override fun login(
        id: String,
        password: String
    ): Resource<User> {
        val barath = Student(
            id = "23cs512",
            name = "Barath",
            dept = "CSE",
            year = 3,
            gender = Gender.MALE,
            attendance = true
        )
        if (id in listOf("23cs512") && password == ".") {
            return Resource.Success(
                barath
            )
        } else if (id == "admin" && password == ".") {
            return Resource.Success(
                Admin(student = barath, level = AdminLevel.HEAD)
            )
        }
        return Resource.Failure("Invalid Username or Password")
    }
}