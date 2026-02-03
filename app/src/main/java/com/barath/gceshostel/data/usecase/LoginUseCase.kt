package com.barath.gceshostel.data.usecase

import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.domain.repository.AuthRepository
import javax.inject.Inject

class LoginUseCase @Inject constructor(
    private val authRepository: AuthRepository,
    private val sessionManager: SessionManager
) {
    suspend operator fun invoke(id: String, password: String, fcmToken: String?): Result<String> {
        if (id.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please Enter RollNo"))
        }

        if (password.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please Enter Password"))
        }
        val response = authRepository.login(id = id, password = password, fcmToken = fcmToken)
        response.onSuccess { user ->
            sessionManager.saveUser(user)
            return Result.success("Login Successful")
        }.onFailure { throwable ->
            return Result.failure(throwable)
        }
        return Result.failure(IllegalArgumentException("Unknown error"))
    }
}