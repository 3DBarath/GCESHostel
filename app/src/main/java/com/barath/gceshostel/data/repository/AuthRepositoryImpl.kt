package com.barath.gceshostel.data.repository

import com.barath.common.data.User
import com.barath.common.dto.LoginRequest
import com.barath.common.dto.OnboardingRequest
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.domain.repository.AuthRepository
import com.google.firebase.crashlytics.FirebaseCrashlytics
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

class AuthRepositoryImpl @Inject constructor(
    private val apiService: ApiService,
    private val sessionManager: SessionManager,
    private val refreshLock: com.barath.gceshostel.data.cloud.RefreshLock
) : AuthRepository {

    // Single serialization point for ALL writes to the token store that must beat any
    // in-flight refresh: refreshes (401-triggered, lifecycle observer, etc.), plus login and
    // logout. The server rotates (revokes) the refresh token on every use, so refreshes must
    // be serialized and must read the LATEST stored refresh token under the lock — otherwise
    // two concurrent refreshes present the same token and one gets a 401 "revoked". And a
    // login/logout must wait for an in-flight refresh to finish so its write lands last —
    // otherwise a stale refresh response could overwrite the freshly-logged-in session.
    // NOTE: the lock lives in RefreshLock (shared with TokenAuthenticator, which refreshes
    // on OkHttp threads outside this class) — never replace with a local Mutex.
    private val refreshMutex get() = refreshLock.mutex

    override suspend fun login(
        identifier: String,
        password: String,
        fcmToken: String?,
        deviceId: String?
    ): Result<Pair<User?, String?>> {

        return com.barath.gceshostel.data.cloud.safeApiCall {
            val request = LoginRequest(identifier = identifier, password = password, fcmToken = fcmToken, deviceId = deviceId)
            val response = apiService.login(request = request)

            // Prefer the type-safe enum field; fall back to the legacy message string
            // to remain compatible with server versions that haven't been updated yet.
            val isOnboarding = response.authStatus == com.barath.common.dto.AuthStatus.ONBOARDING_REQUIRED
                || response.message == "ONBOARDING_REQUIRED"

            when {
                isOnboarding -> {
                    val tempToken = response.token
                        ?: throw Exception("Onboarding required but token missing")
                    Pair(null, tempToken)
                }
                response.success -> {
                    // Take the refresh mutex so a login can't interleave with an in-flight
                    // token refresh — login must always be the last writer of the token store,
                    // otherwise a stale refresh response could clobber the fresh session.
                    refreshMutex.withLock {
                        if (response.token != null) sessionManager.saveToken(response.token!!)
                        if (response.refreshToken != null) sessionManager.saveRefreshToken(response.refreshToken!!)
                        sessionManager.saveUser(response.user!!)
                    }
                    Pair(response.user!!, response.token)
                }
                else -> throw Exception(response.message ?: "Login Failed")
            }
        }
    }


    override suspend fun completeOnboarding(
        token: String,
        request: OnboardingRequest
    ): Result<Pair<User, String>> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.completeOnboarding(token = "Bearer $token", request = request)
            if (response.success && response.user != null && response.token != null) {
                // Same last-writer guarantee as login: never clobber a fresher session.
                refreshMutex.withLock {
                    sessionManager.saveToken(response.token!!)
                    // Also save the refresh token so the session can be silently renewed
                    // after onboarding (same as normal login does).
                    if (response.refreshToken != null) sessionManager.saveRefreshToken(response.refreshToken!!)
                    sessionManager.saveUser(response.user!!)
                }
                Pair(response.user!!, response.token!!)
            } else {
                throw Exception(response.message ?: "Onboarding failed")
            }
        }
    }

    override suspend fun onboardingForm(token: String): Result<com.barath.common.dto.OnboardingForm> =
        com.barath.gceshostel.data.cloud.safeApiCall { apiService.onboardingForm(token = "Bearer $token") }

    override suspend fun syncFcmToken(userId: String, fcmToken: String): Result<Unit> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val request = com.barath.common.dto.FcmTokenRequest(userId, fcmToken)
            val response = apiService.updateFcmToken(request)






            if (!response.success) {
                throw Exception(response.message ?: "Failed to sync token")
            }
        }
    }

    override suspend fun refreshAccessToken(): Result<com.barath.common.dto.AuthResponse> {
        return refreshMutex.withLock {
            val refreshToken = sessionManager.getRefreshToken()
                ?: return Result.failure(com.barath.gceshostel.data.cloud.ApiException(401, "No refresh token available"))
            com.barath.gceshostel.data.cloud.safeApiCall {
                val request = com.barath.common.dto.RefreshTokenRequest(refreshToken)
                val response = apiService.refreshToken(request)

                if (response.success) {
                    // Only persist the rotated tokens if the refresh token we used is still
                    // the stored one. If a login/logout replaced it while the request was in
                    // flight, that newer value must win — otherwise this stale response would
                    // clobber the freshly-logged-in session with a token the server has since
                    // revoked. (Login/onboarding/logout also take this mutex, so this guard is
                    // defense-in-depth against direct sessionManager.logout() callers, e.g.
                    // AppLifecycleObserver and performTokenRefresh.)
                    if (sessionManager.getRefreshToken() == refreshToken) {
                        if (response.token != null) {
                            sessionManager.saveToken(response.token!!)
                        }
                        if (response.refreshToken != null) {
                            sessionManager.saveRefreshToken(response.refreshToken!!)
                        }
                    }
                    response
                } else {
                    // The server returned HTTP 401, but even if it somehow returned 200 with
                    // success=false (invalid/expired/revoked token), we throw an ApiException
                    // with code 401 so AuthInterceptor correctly classifies it as an auth
                    // failure and triggers logout — not a silent network-error swallow.
                    throw com.barath.gceshostel.data.cloud.ApiException(
                        code = 401,
                        message = response.message ?: "Token refresh failed"
                    )
                }
            }
        }
    }

    override suspend fun getProfile(forceRefresh: Boolean): Result<User> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val isStale = sessionManager.isProfileStale()
            val cachedUser = sessionManager.getUser().firstOrNull()

            if (!forceRefresh && !isStale && cachedUser != null) {
                cachedUser!!
            } else {
                try {
                    val response = apiService.getProfile()
                    if (response.success && response.data != null) {
                        val user = response.data!!
                        sessionManager.saveUser(user)
                        sessionManager.saveLastProfileFetchedAt(System.currentTimeMillis())
                        user
                    } else {
                        cachedUser ?: throw Exception(response.message ?: "Failed to fetch profile")
                    }
                } catch (e: Exception) {
                    runCatching { FirebaseCrashlytics.getInstance().recordException(e) }
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    // Fallback to stale cache if network fails, as a best-effort approach.
                    cachedUser ?: throw e
                }
            }
        }
    }

    override suspend fun logout(): Result<Unit> {
        val networkResult = com.barath.gceshostel.data.cloud.safeApiCall {
            apiService.logout()
        }
        // Always clear local credentials/session even if the server call fails or device is offline.
        refreshMutex.withLock {
            sessionManager.clearTokens()
            sessionManager.logout()
        }
        return networkResult.map { }
    }

    override suspend fun forgotPassword(email: String): Result<String> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val request = com.barath.common.dto.ForgotPasswordRequest(email, "APP")
            val response = apiService.forgotPassword(request)
            if (response.success) {
                response.message ?: "Password reset link sent to your email"
            } else {
                throw Exception(response.message ?: "Failed to send reset email")
            }
        }
    }

    override suspend fun resetPassword(token: String, newPassword: String): Result<String> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val request = com.barath.common.dto.ResetPasswordRequest(token, newPassword)
            val response = apiService.resetPassword(request)
            if (response.success) {
                response.message ?: "Password reset successfully"
            } else {
                throw Exception(response.message ?: "Failed to reset password")
            }
        }
    }

    override suspend fun getSystemStatus(): Result<com.barath.common.dto.SystemStatusResponse> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.getSystemStatus()
            if (response.isSuccessful && response.body() != null) {
                response.body()!!
            } else {
                throw Exception("Failed to fetch system status")
            }
        }
    }

    override suspend fun getMyAuditLogs(): Result<List<com.barath.common.dto.AdminLogEntryDTO>> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.getMyAuditLogs()
            if (response.success && response.data != null) {
                response.data!!
            } else {
                throw Exception(response.message ?: "Failed to fetch audit logs")
            }
        }
    }

    override suspend fun clearMyAuditLog(logId: Long): Result<String> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.clearMyAuditLog(logId)
            if (response.success) {
                response.data ?: response.message ?: "Log entry cleared"
            } else {
                throw Exception(response.message ?: "Failed to clear log entry")
            }
        }
    }
}