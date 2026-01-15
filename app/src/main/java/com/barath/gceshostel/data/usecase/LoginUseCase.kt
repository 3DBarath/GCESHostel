package com.barath.gceshostel.data.usecase

import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.domain.data.User
import com.barath.gceshostel.domain.repository.AuthRepository
import com.barath.gceshostel.utils.Resource
import javax.inject.Inject

class LoginUseCase @Inject constructor(
    private val authRepository: AuthRepository,
    private val sessionManager: SessionManager
) {
    suspend operator fun invoke(id: String, password: String): Resource<Any> {
        if (id.isEmpty()) {
            return Resource.Failure("Please Enter RollNo")
        }

        if (password.isEmpty()) {
            return Resource.Failure("Please Enter Password")
        }
        when (val user = authRepository.login(id = id, password = password)) {
            is Resource.Success<*> -> {
                sessionManager.saveUser(user.data as User)
                return Resource.Success("")
            }

            else -> {
                return user
            }
        }

    }
}