package com.barath.gceshostel.domain.usecase

import android.content.Context
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.domain.repository.AuthRepository
import com.barath.gceshostel.utils.DeviceIdProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

sealed class LoginUseCaseResult {
    data object Success : LoginUseCaseResult()
    data class OnboardingRequired(val token: String) : LoginUseCaseResult()
    data class Error(val message: String) : LoginUseCaseResult()
}

class LoginUseCase @Inject constructor(
    private val authRepository: AuthRepository,
    private val sessionManager: SessionManager,
    @ApplicationContext private val context: Context
) {
    suspend operator fun invoke(id: String, password: String, fcmToken: String?): LoginUseCaseResult {

        if (id.isEmpty()) {
            return LoginUseCaseResult.Error("Please Enter RollNo")
        }

        if (password.isEmpty()) {
            return LoginUseCaseResult.Error("Please Enter Password")
        }


        val deviceId = DeviceIdProvider.getDeviceId(context)


        val result = authRepository.login(
            id = id,
            password = password,
            fcmToken = fcmToken,
            deviceId = deviceId
        )


        return result.fold(
            onSuccess = { (user, token) ->

                if (user == null && token != null) {

                    sessionManager.saveOnboardingToken(token)
                    return@fold LoginUseCaseResult.OnboardingRequired(token)
                }


                if (user != null && token != null) {
                    sessionManager.saveUser(user)
                    sessionManager.saveToken(token)
                    return@fold LoginUseCaseResult.Success
                }


                LoginUseCaseResult.Error("Login failed: Invalid server response")
            },
            onFailure = { throwable ->

                LoginUseCaseResult.Error(throwable.message ?: "An unknown error occurred")
            }
        )
    }
}