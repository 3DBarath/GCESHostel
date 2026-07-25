package com.barath.gceshostel.data.cloud

import com.barath.common.dto.ApiResponse
import com.google.firebase.crashlytics.FirebaseCrashlytics
import retrofit2.HttpException
import java.io.IOException
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.withLock


open class ApiException(val code: Int, override val message: String, cause: Throwable? = null) : Exception(message, cause)
class NetworkException(override val message: String, cause: Throwable? = null) : java.io.IOException(message, cause)

private val refreshMutex = kotlinx.coroutines.sync.Mutex()

// ── Rate-Limit Cooldown (self-block) ───────────
// Once the server returns 429, the client blocks ALL API calls for the
// duration so it doesn't waste requests hammering a banned endpoint.
private var rateLimitCooldownUntil: Long = 0L // epoch millis

private fun isInRateLimitCooldown(): Boolean {
    if (rateLimitCooldownUntil == 0L) return false
    if (System.currentTimeMillis() < rateLimitCooldownUntil) return true
    rateLimitCooldownUntil = 0L // expired
    return false
}

private fun setRateLimitCooldown(retryAfterSeconds: Long) {
    val clampedSeconds = retryAfterSeconds.coerceIn(1, 3600) // max 1 hour
    rateLimitCooldownUntil = System.currentTimeMillis() + (clampedSeconds * 1000L)
    android.util.Log.w("SafeApiCall", "Rate limited: blocking requests for ${clampedSeconds}s")
}

private fun checkAndFailIfCooldown(): Result<Nothing>? {
    if (isInRateLimitCooldown()) {
        val remaining = (rateLimitCooldownUntil - System.currentTimeMillis()) / 1000
        return Result.failure(ApiException(429, "Server is busy. Please try again in ${remaining}s."))
    }
    return null
}

suspend fun <T> safeApiCall(
    sessionManager: com.barath.gceshostel.data.local.SessionManager? = null,
    authRepository: com.barath.gceshostel.domain.repository.AuthRepository? = null,
    apiCall: suspend () -> T
): Result<T> {
    // Self-block: fail fast if currently in cooldown
    checkAndFailIfCooldown()?.let { return it }

    var currentRetry = 0
    val maxRetries = 3
    val initialDelay = 500L
    val factor = 2.0
    val maxDelay = 3000L
    var authRetryAttempted = false

    while (true) {
        try {
            val response = apiCall()
            return Result.success(response)
        } catch (e: HttpException) {
            val code = e.code()
            
            if (code == 401 && sessionManager != null && authRepository != null && !authRetryAttempted) {
                authRetryAttempted = true
                val refreshResult = performTokenRefresh(sessionManager, authRepository)
                if (refreshResult.isSuccess) {
                    continue // Retry after refresh
                } else {
                    return Result.failure(ApiException(code, "Session expired. Please login again.", e))
                }
            }

            if (code == 401) {
                // Return failure if 401 persists after retry or if refresh components are missing
                return Result.failure(ApiException(code, "Session expired. Please login again.", e))
            }

            if (code >= 500 || code == 429) {
                if (currentRetry < maxRetries) {
                    currentRetry++
                    val delayTime = (initialDelay * Math.pow(factor, (currentRetry - 1).toDouble())).toLong().coerceAtMost(maxDelay)
                    kotlinx.coroutines.delay(delayTime)
                    continue
                }
            }

            val errorMessage = if (code == 429) {
                val retryAfterHeader = e.response()?.headers()?.get("Retry-After")
                    ?: e.response()?.headers()?.get("X-Rate-Limit-Retry-After-Seconds")

                if (retryAfterHeader != null) {
                    try {
                        val seconds = retryAfterHeader.toLong()
                        setRateLimitCooldown(seconds)
                        val timeString = when {
                            seconds < 60 -> "$seconds sec"
                            seconds < 3600 -> "${seconds / 60} min"
                            else -> "${seconds / 3600} hr"
                        }
                        "Rate limited for $timeString."
                    } catch (ex: Exception) {
                        setRateLimitCooldown(300)
                        "Rate limit exceeded. Please try again later."
                    }
                } else {
                    setRateLimitCooldown(300)
                    parseErrorBody(e)
                }
            } else {
                parseErrorBody(e)
            }

            if (code >= 500) {
                FirebaseCrashlytics.getInstance().log("Network: Server error ($code) during API call")
                FirebaseCrashlytics.getInstance().recordException(e)
            }

            return Result.failure(ApiException(code, errorMessage, e))
        } catch (e: IOException) {
            if (currentRetry < maxRetries) {
                currentRetry++
                val delayTime = (initialDelay * Math.pow(factor, (currentRetry - 1).toDouble())).toLong().coerceAtMost(maxDelay)
                kotlinx.coroutines.delay(delayTime)
                continue
            }
            return Result.failure(NetworkException("Please check your internet connection.", e))
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            
            FirebaseCrashlytics.getInstance().log("Network: Unexpected exception during API call: ${e.message}")
            FirebaseCrashlytics.getInstance().recordException(e)
            
            val message = e.message ?: "An unexpected error occurred. Please try again."
            return Result.failure(Exception(message, e))
        }
    }
}

private suspend fun performTokenRefresh(
    sessionManager: com.barath.gceshostel.data.local.SessionManager,
    authRepository: com.barath.gceshostel.domain.repository.AuthRepository
): Result<Unit> {
    return refreshMutex.withLock {
        val refreshToken = sessionManager.getRefreshToken() ?: return Result.failure(Exception("No refresh token"))
        val result = authRepository.refreshAccessToken(refreshToken)
        if (result.isSuccess) {
            Result.success(Unit)
        } else {
            sessionManager.logout()
            Result.failure(Exception("Refresh failed"))
        }
    }
}


suspend fun <T> safeApiRequest(
    sessionManager: com.barath.gceshostel.data.local.SessionManager? = null,
    authRepository: com.barath.gceshostel.domain.repository.AuthRepository? = null,
    apiCall: suspend () -> ApiResponse<T>
): Result<T> {
    // Self-block: fail fast if currently in cooldown
    checkAndFailIfCooldown()?.let { return it }

    var currentRetry = 0
    val maxRetries = 3
    val initialDelay = 500L
    val factor = 2.0
    val maxDelay = 3000L
    var authRetryAttempted = false

    while (true) {
        try {
            val response = apiCall()
            if (response.success) {
                val data = response.data
                if (data != null) {
                    return Result.success(data)
                } else {
                    return Result.failure(Exception(response.message ?: "Request succeeded but returned no data"))
                }
            } else {
                return Result.failure(Exception(response.message ?: "Request failed"))
            }
        } catch (e: HttpException) {
            val code = e.code()
            if (code == 401 && sessionManager != null && authRepository != null && !authRetryAttempted) {
                authRetryAttempted = true
                val refreshResult = performTokenRefresh(sessionManager, authRepository)
                if (refreshResult.isSuccess) continue
                else return Result.failure(ApiException(code, "Session expired. Please login again.", e))
            }
            if (code == 401) {
                return Result.failure(ApiException(code, "Session expired. Please login again.", e))
            }

            if (code >= 500 || code == 429) {
                if (currentRetry < maxRetries) {
                    currentRetry++
                    val delayTime = (initialDelay * Math.pow(factor, (currentRetry - 1).toDouble())).toLong().coerceAtMost(maxDelay)
                    kotlinx.coroutines.delay(delayTime)
                    continue
                }
                // Exhausted retries — set cooldown on 429
                if (code == 429) {
                    val retryAfter = e.response()?.headers()?.get("Retry-After")
                        ?: e.response()?.headers()?.get("X-Rate-Limit-Retry-After-Seconds")
                    setRateLimitCooldown(retryAfter?.toLongOrNull() ?: 300)
                    val msg = if (retryAfter != null) "Rate limited for ${retryAfter}s." else "Rate limit exceeded."
                    return Result.failure(ApiException(429, msg, e))
                }
            }
            return Result.failure(Exception(parseErrorBody(e)))
        } catch (e: IOException) {
            if (currentRetry < maxRetries) {
                currentRetry++
                val delayTime = (initialDelay * Math.pow(factor, (currentRetry - 1).toDouble())).toLong().coerceAtMost(maxDelay)
                kotlinx.coroutines.delay(delayTime)
                continue
            }
            return Result.failure(Exception("Please check your internet connection."))
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            FirebaseCrashlytics.getInstance().log("Network: Unexpected exception during safeApiRequest: ${e.message}")
            FirebaseCrashlytics.getInstance().recordException(e)
            val message = e.message ?: "An unexpected error occurred. Please try again."
            return Result.failure(Exception(message))
        }
    }
}


suspend fun safeApiMessage(
    sessionManager: com.barath.gceshostel.data.local.SessionManager? = null,
    authRepository: com.barath.gceshostel.domain.repository.AuthRepository? = null,
    apiCall: suspend () -> ApiResponse<String>
): Result<String> {
    // Self-block: fail fast if currently in cooldown
    checkAndFailIfCooldown()?.let { return it }

    var currentRetry = 0
    val maxRetries = 3
    val initialDelay = 500L
    val factor = 2.0
    val maxDelay = 3000L
    var authRetryAttempted = false

    while (true) {
        try {
            val response = apiCall()
            if (response.success) {
                return Result.success(response.message ?: "Success")
            } else {
                return Result.failure(Exception(response.message ?: "Request failed"))
            }
        } catch (e: HttpException) {
            val code = e.code()
            if (code == 401 && sessionManager != null && authRepository != null && !authRetryAttempted) {
                authRetryAttempted = true
                val refreshResult = performTokenRefresh(sessionManager, authRepository)
                if (refreshResult.isSuccess) continue
                else return Result.failure(ApiException(code, "Session expired. Please login again.", e))
            }
            if (code == 401) {
                return Result.failure(ApiException(code, "Session expired. Please login again.", e))
            }

            if (code >= 500 || code == 429) {
                if (currentRetry < maxRetries) {
                    currentRetry++
                    val delayTime = (initialDelay * Math.pow(factor, (currentRetry - 1).toDouble())).toLong().coerceAtMost(maxDelay)
                    kotlinx.coroutines.delay(delayTime)
                    continue
                }
                // Exhausted retries — set cooldown on 429
                if (code == 429) {
                    val retryAfter = e.response()?.headers()?.get("Retry-After")
                        ?: e.response()?.headers()?.get("X-Rate-Limit-Retry-After-Seconds")
                    setRateLimitCooldown(retryAfter?.toLongOrNull() ?: 300)
                    val msg = if (retryAfter != null) "Rate limited for ${retryAfter}s." else "Rate limit exceeded."
                    return Result.failure(ApiException(429, msg, e))
                }
            }
            return Result.failure(Exception(parseErrorBody(e)))
        } catch (e: IOException) {
            if (currentRetry < maxRetries) {
                currentRetry++
                val delayTime = (initialDelay * Math.pow(factor, (currentRetry - 1).toDouble())).toLong().coerceAtMost(maxDelay)
                kotlinx.coroutines.delay(delayTime)
                continue
            }
            return Result.failure(Exception("Please check your internet connection."))
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            FirebaseCrashlytics.getInstance().log("Network: Unexpected exception during safeApiMessage: ${e.message}")
            FirebaseCrashlytics.getInstance().recordException(e)
            val message = e.message ?: "An unexpected error occurred. Please try again."
            return Result.failure(Exception(message))
        }
    }
}

private fun parseErrorBody(exception: HttpException): String {
    return try {
        val errorJson = exception.response()?.errorBody()?.string()
        if (errorJson != null) {


            val json = errorJson.trim()
            if (json.startsWith("{")) {


                val match = "\"message\"\\s*:\\s*\"(.*?)\"".toRegex().find(json)
                match?.groupValues?.get(1) ?: "Server error: ${exception.code()}"
            } else {
                "Server error: ${exception.code()}"
            }
        } else {
            "Server error: ${exception.code()}"
        }
    } catch (e: Exception) {
        "Server error: ${exception.code()}"
    }
}
