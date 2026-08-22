package com.barath.gceshostel.domain.usecase

import com.barath.gceshostel.data.local.AndroidDeviceInfoProvider
import com.barath.gceshostel.domain.repository.AuthRepository
import javax.inject.Inject

sealed class LoginUseCaseResult {
    data object Success : LoginUseCaseResult()
    data class OnboardingRequired(val token: String) : LoginUseCaseResult()
    data class Error(val message: String) : LoginUseCaseResult()
}

/**
 * Orchestrates the login flow. Owns validation logic and result routing.
 *
 * Persistence (token/user save) is the repository's responsibility — this use
 * case does NOT duplicate those saves. It only reads the result and maps it to
 * a UI-facing outcome.
 *
 * This class has zero Android imports — it is a pure Kotlin domain class and
 * can be unit-tested on the JVM without Robolectric or a device.
 */
class LoginUseCase @Inject constructor(
    private val authRepository: AuthRepository,
    private val deviceInfoProvider: AndroidDeviceInfoProvider
) {
    suspend operator fun invoke(identifier: String, password: String, fcmToken: String?): LoginUseCaseResult {

        if (identifier.isEmpty()) {
            return LoginUseCaseResult.Error("Please enter Register Number")
        }

        if (password.isEmpty()) {
            return LoginUseCaseResult.Error("Please Enter Password")
        }

        val deviceId = deviceInfoProvider.getDeviceId()

        val result = authRepository.login(
            identifier = identifier,
            password = password,
            fcmToken = fcmToken,
            deviceId = deviceId
        )

        return result.fold(
            onSuccess = { (user, token) ->
                when {
                    user == null && token != null -> LoginUseCaseResult.OnboardingRequired(token)
                    user != null && token != null -> LoginUseCaseResult.Success
                    else -> LoginUseCaseResult.Error("Login failed: Invalid server response")
                }
            },
            onFailure = { throwable ->
                LoginUseCaseResult.Error(throwable.message ?: "An unknown error occurred")
            }
        )
    }
}