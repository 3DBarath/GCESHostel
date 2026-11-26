package com.barath.gceshostel.data.cloud

import com.barath.common.dto.ApiResponse
import com.google.firebase.crashlytics.FirebaseCrashlytics
import retrofit2.HttpException
import java.io.IOException
import kotlinx.coroutines.*

open class ApiException(val code: Int, override val message: String, cause: Throwable? = null) : Exception(message, cause)
class NetworkException(override val message: String, cause: Throwable? = null) : java.io.IOException(message, cause)

// ── Rate-Limit Cooldown (self-block) ───────────
@Volatile
private var rateLimitCooldownUntil: Long = 0L

private fun isInRateLimitCooldown(): Boolean {
    if (rateLimitCooldownUntil == 0L) return false
    if (System.currentTimeMillis() < rateLimitCooldownUntil) return true
    rateLimitCooldownUntil = 0L
    return false
}

private fun setRateLimitCooldown(retryAfterSeconds: Long) {
    if (retryAfterSeconds <= 0L) return
    // ponytail: capped at 5 min, not 24h — a stale/ip-shared ban must never freeze
    // the whole app (global cooldown blocks ALL endpoints) for hours.
    val clampedSeconds = retryAfterSeconds.coerceIn(1, 300)
    rateLimitCooldownUntil = System.currentTimeMillis() + (clampedSeconds * 1000L)
    android.util.Log.w("SafeApiCall", "Server requested rate limit cooldown for ${clampedSeconds}s")
}

private fun checkAndFailIfCooldown(): Result<Nothing>? {
    if (isInRateLimitCooldown()) {
        val remaining = (rateLimitCooldownUntil - System.currentTimeMillis()) / 1000
        return Result.failure(ApiException(429, "Server is busy. Please try again in ${remaining}s."))
    }
    return null
}

private fun handle429(e: HttpException): ApiException {
    val retryAfterHeader = e.response()?.headers()?.get("Retry-After")
        ?: e.response()?.headers()?.get("X-Rate-Limit-Retry-After-Seconds")
    val seconds = retryAfterHeader?.toLongOrNull()
    if (seconds != null && seconds > 0) setRateLimitCooldown(seconds)
    val serverMsg = parseErrorBody(e)
    val errorMessage = if (serverMsg.startsWith("Server error:")) {
        if (seconds != null && seconds > 0) {
            val timeString = when {
                seconds < 60 -> "$seconds sec"
                seconds < 3600 -> "${seconds / 60} min"
                else -> "${seconds / 3600} hr"
            }
            "Rate limited. Please try again in $timeString."
        } else "Rate limit exceeded. Please try again later."
    } else serverMsg
    return ApiException(429, errorMessage, e)
}

// ── Shared retry helpers ───────────
private const val MAX_RETRIES = 3
private const val INITIAL_DELAY_MS = 500L
private const val MAX_DELAY_MS = 3000L
private const val RETRY_FACTOR = 2.0

private fun retryDelay(attempt: Int): Long =
    (INITIAL_DELAY_MS * Math.pow(RETRY_FACTOR, (attempt - 1).toDouble())).toLong().coerceAtMost(MAX_DELAY_MS)

suspend fun <T> safeApiCall(
    sessionManager: com.barath.gceshostel.data.local.SessionManager? = null,
    authRepository: com.barath.gceshostel.domain.repository.AuthRepository? = null,
    apiCall: suspend () -> T
): Result<T> {
    checkAndFailIfCooldown()?.let { return it }
    var currentRetry = 0
    var authRetryAttempted = false
    while (true) {
        try {
            return Result.success(apiCall())
        } catch (e: HttpException) {
            val code = e.code()
            if (code == 401 && sessionManager != null && authRepository != null && !authRetryAttempted) {
                authRetryAttempted = true
                val refreshResult = performTokenRefresh(sessionManager, authRepository)
                if (refreshResult.isSuccess) continue
                return Result.failure(refreshResult.exceptionOrNull() ?: ApiException(code, "Session expired. Please login again.", e))
            }
            if (code == 401) return Result.failure(ApiException(code, "Session expired. Please login again.", e))
            if (code == 429) return Result.failure(handle429(e))
            if (code >= 500 && currentRetry < MAX_RETRIES) { currentRetry++; delay(retryDelay(currentRetry)); continue }
            if (code >= 500) { runCatching { FirebaseCrashlytics.getInstance().log("Network: Server error ($code) during API call"); FirebaseCrashlytics.getInstance().recordException(e) } }
            return Result.failure(ApiException(code, parseErrorBody(e), e))
        } catch (e: IOException) {
            if (currentRetry < MAX_RETRIES) { currentRetry++; delay(retryDelay(currentRetry)); continue }
            return Result.failure(NetworkException("Please check your internet connection.", e))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            runCatching { FirebaseCrashlytics.getInstance().log("Network: Unexpected exception during API call: ${e.message}"); FirebaseCrashlytics.getInstance().recordException(e) }
            return Result.failure(Exception(e.message ?: "An unexpected error occurred. Please try again.", e))
        }
    }
}

private suspend fun performTokenRefresh(
    sessionManager: com.barath.gceshostel.data.local.SessionManager,
    authRepository: com.barath.gceshostel.domain.repository.AuthRepository
): Result<Unit> {
    val result = authRepository.refreshAccessToken()
    if (result.isSuccess) return Result.success(Unit)
    val error = result.exceptionOrNull()
    if (error is ApiException && (error.code == 401 || error.code == 403)) {
        sessionManager.expireSession()
        return Result.failure(error)
    }
    return Result.failure(error ?: Exception("Refresh failed"))
}

suspend fun <T> safeApiRequest(
    sessionManager: com.barath.gceshostel.data.local.SessionManager? = null,
    authRepository: com.barath.gceshostel.domain.repository.AuthRepository? = null,
    apiCall: suspend () -> ApiResponse<T>
): Result<T> {
    checkAndFailIfCooldown()?.let { return it }
    var currentRetry = 0
    var authRetryAttempted = false
    while (true) {
        try {
            val response = apiCall()
            if (response.success) {
                val data = response.data
                if (data != null) return Result.success(data)
                return Result.failure(Exception(response.message ?: "Request succeeded but returned no data"))
            }
            return Result.failure(Exception(response.message ?: "Request failed"))
        } catch (e: HttpException) {
            val code = e.code()
            if (code == 401 && sessionManager != null && authRepository != null && !authRetryAttempted) {
                authRetryAttempted = true
                val refreshResult = performTokenRefresh(sessionManager, authRepository)
                if (refreshResult.isSuccess) continue
                return Result.failure(refreshResult.exceptionOrNull() ?: ApiException(code, "Session expired. Please login again.", e))
            }
            if (code == 401) return Result.failure(ApiException(code, "Session expired. Please login again.", e))
            if (code == 429) return Result.failure(handle429(e))
            if (code >= 500 && currentRetry < MAX_RETRIES) { currentRetry++; delay(retryDelay(currentRetry)); continue }
            return Result.failure(Exception(parseErrorBody(e)))
        } catch (e: IOException) {
            if (currentRetry < MAX_RETRIES) { currentRetry++; delay(retryDelay(currentRetry)); continue }
            return Result.failure(Exception("Please check your internet connection."))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            runCatching { FirebaseCrashlytics.getInstance().log("Network: Unexpected exception during safeApiRequest: ${e.message}"); FirebaseCrashlytics.getInstance().recordException(e) }
            return Result.failure(Exception(e.message ?: "An unexpected error occurred. Please try again."))
        }
    }
}

suspend fun safeApiMessage(
    sessionManager: com.barath.gceshostel.data.local.SessionManager? = null,
    authRepository: com.barath.gceshostel.domain.repository.AuthRepository? = null,
    apiCall: suspend () -> ApiResponse<String>
): Result<String> {
    checkAndFailIfCooldown()?.let { return it }
    var currentRetry = 0
    var authRetryAttempted = false
    while (true) {
        try {
            val response = apiCall()
            if (response.success) return Result.success(response.message ?: "Success")
            return Result.failure(Exception(response.message ?: "Request failed"))
        } catch (e: HttpException) {
            val code = e.code()
            if (code == 401 && sessionManager != null && authRepository != null && !authRetryAttempted) {
                authRetryAttempted = true
                val refreshResult = performTokenRefresh(sessionManager, authRepository)
                if (refreshResult.isSuccess) continue
                return Result.failure(refreshResult.exceptionOrNull() ?: ApiException(code, "Session expired. Please login again.", e))
            }
            if (code == 401) return Result.failure(ApiException(code, "Session expired. Please login again.", e))
            if (code == 429) return Result.failure(handle429(e))
            if (code >= 500 && currentRetry < MAX_RETRIES) { currentRetry++; delay(retryDelay(currentRetry)); continue }
            return Result.failure(Exception(parseErrorBody(e)))
        } catch (e: IOException) {
            if (currentRetry < MAX_RETRIES) { currentRetry++; delay(retryDelay(currentRetry)); continue }
            return Result.failure(Exception("Please check your internet connection."))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            runCatching { FirebaseCrashlytics.getInstance().log("Network: Unexpected exception during safeApiMessage: ${e.message}"); FirebaseCrashlytics.getInstance().recordException(e) }
            return Result.failure(Exception(e.message ?: "An unexpected error occurred. Please try again."))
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
            } else "Server error: ${exception.code()}"
        } else "Server error: ${exception.code()}"
    } catch (e: Exception) { "Server error: ${exception.code()}" }
}
