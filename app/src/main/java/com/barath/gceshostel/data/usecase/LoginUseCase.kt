package com.barath.gceshostel.data.usecase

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
        // 1. Validation
        if (id.isEmpty()) {
            return LoginUseCaseResult.Error("Please Enter RollNo")
        }

        if (password.isEmpty()) {
            return LoginUseCaseResult.Error("Please Enter Password")
        }

        // 2. Get Device ID
        val deviceId = DeviceIdProvider.getDeviceId(context)

        // 3. Call Repository
        // Assumes repository returns Result<Pair<User?, String?>>
        val result = authRepository.login(
            id = id,
            password = password,
            fcmToken = fcmToken,
            deviceId = deviceId
        )

        // 4. Handle Result
        return result.fold(
            onSuccess = { (user, token) ->
                // CASE 1: Onboarding Required (User is null, but we have a temp token)
                if (user == null && token != null) {
                    // CRITICAL: Save the token synchronously before returning
                    sessionManager.saveOnboardingToken(token)
                    return@fold LoginUseCaseResult.OnboardingRequired(token)
                }

                // CASE 2: Normal Login (User exists, we have a session token)
                if (user != null && token != null) {
                    sessionManager.saveUser(user)
                    sessionManager.saveToken(token)
                    return@fold LoginUseCaseResult.Success
                }

                // Fallback: This happens if backend sends success but no data
                LoginUseCaseResult.Error("Login failed: Invalid server response")
            },
            onFailure = { throwable ->
                // Handle network errors or API errors (e.g. 401, 500)
                LoginUseCaseResult.Error(throwable.message ?: "An unknown error occurred")
            }
        )
    }
}