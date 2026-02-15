package com.barath.gceshostel.data.cloud

import com.barath.common.dto.ApiResponse
import retrofit2.HttpException
import java.io.IOException

/**
 * Executes an API call safely and returns a Result.
 * Handles network errors, HTTP errors (parsing the error body), and other exceptions.
 * Returns user-friendly error messages.
 */
suspend fun <T> safeApiCall(apiCall: suspend () -> T): Result<T> {
    return try {
        val response = apiCall()
        // If the call returns an ApiResponse (which is common in this app),
        // we might want to check response.success here too, but since the return type T
        // implies the raw object, we trust the caller or trust that 200 OK means success.
        // However, if the API uses ApiResponse wrapper, we should check it.
        // But since this is a generic <T>, we can't cast T to ApiResponse<*> easily without reified.
        // For strict typing, we assume successful return from Retrofit means valid data.
        Result.success(response)
    } catch (e: HttpException) {
        if (e.code() == 429) {
            // Rate Limit Exceeded
            val retryAfterHeader = e.response()?.headers()?.get("Retry-After")
                ?: e.response()?.headers()?.get("X-Rate-Limit-Retry-After-Seconds")

            val message = if (retryAfterHeader != null) {
                try {
                    val seconds = retryAfterHeader.toLong()
                    val timeString = when {
                        seconds < 60 -> "$seconds sec"
                        seconds < 3600 -> "${seconds / 60} min"
                        else -> "${seconds / 3600} hr"
                    }
                    "You cannot try for $timeString."
                } catch (ex: Exception) {
                    "Rate limit exceeded. Please try again later."
                }
            } else {
                parseErrorBody(e) // Fallback to body message
            }
            Result.failure(Exception(message))
        } else {
            val errorMessage = parseErrorBody(e)
            Result.failure(Exception(errorMessage))
        }
    } catch (e: IOException) {
        // Network errors (no internet, timeout, etc.)
        Result.failure(Exception("Please check your internet connection."))
    } catch (e: Exception) {
        // Rethrow CancellationException to support coroutine cancellation
        if (e is kotlinx.coroutines.CancellationException) throw e

        // Generic unknown errors - but preserve message if it exists (for logic errors like "Incorrect Password")
        val message = e.message ?: "An unexpected error occurred. Please try again."
        Result.failure(Exception(message))
    }
}

/**
 * Wraps an API call that returns ApiResponse<T> and unwraps the data.
 * If success=false, throws an exception with the message.
 */
suspend fun <T> safeApiRequest(apiCall: suspend () -> ApiResponse<T>): Result<T> {
    return try {
        val response = apiCall()
        if (response.success) {
            val data = response.data
            // If data is null but success is true, we might need to handle Unit/Void cases.
            // But Kotlin nullability will handle T?.
            if (data != null) {
                Result.success(data)
            } else {
                // If T is nullable, valid. If T is non-null, this might be an issue?
                // We will return generic success or cast.
                @Suppress("UNCHECKED_CAST")
                Result.success(data as T)
            }
        } else {
            Result.failure(Exception(response.message ?: "Request failed"))
        }
    } catch (e: HttpException) {
        Result.failure(Exception(parseErrorBody(e)))
    } catch (e: IOException) {
        Result.failure(Exception("Please check your internet connection."))
    } catch (e: Exception) {
        // Rethrow CancellationException
        if (e is kotlinx.coroutines.CancellationException) throw e
        val message = e.message ?: "An unexpected error occurred. Please try again."
        Result.failure(Exception(message))
    }
}

// Special version for calls returning ApiResponse<Unit> or just message strings
suspend fun safeApiMessage(apiCall: suspend () -> ApiResponse<String>): Result<String> {
    return try {
        val response = apiCall()
        if (response.success) {
            Result.success(response.message ?: "Success")
        } else {
            Result.failure(Exception(response.message ?: "Request failed"))
        }
    } catch (e: HttpException) {
        Result.failure(Exception(parseErrorBody(e)))
    } catch (e: IOException) {
        Result.failure(Exception("Please check your internet connection."))
    } catch (e: Exception) {
        // Rethrow CancellationException
        if (e is kotlinx.coroutines.CancellationException) throw e
        val message = e.message ?: "An unexpected error occurred. Please try again."
        Result.failure(Exception(message))
    }
}

private fun parseErrorBody(exception: HttpException): String {
    return try {
        val errorJson = exception.response()?.errorBody()?.string()
        if (errorJson != null) {
            // Try to parse basic ApiResponse structure manually or with regex for speed/simplicity
            // or assume standard JSON format: {"success":false,"message":"Real error message", ...}
            // We use simple string searching to avoid complex serialization dependencies if possible,
            // but since we have kotlinx, let's try to extract "message" field.

            // Heuristic cleaning
            val json = errorJson.trim()
            if (json.startsWith("{")) {
                // Simple manual parser for "message" field
                // format: ... "message":"The actual message" ...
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
