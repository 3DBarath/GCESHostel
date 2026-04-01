package com.barath.gceshostel.data.cloud

import com.barath.common.dto.ApiResponse
import com.google.firebase.crashlytics.FirebaseCrashlytics
import retrofit2.HttpException
import java.io.IOException


open class ApiException(val code: Int, override val message: String, cause: Throwable? = null) : Exception(message, cause)
class NetworkException(override val message: String, cause: Throwable? = null) : java.io.IOException(message, cause)

suspend fun <T> safeApiCall(apiCall: suspend () -> T): Result<T> {
    return try {
        val response = apiCall()
        Result.success(response)
    } catch (e: HttpException) {
        val code = e.code()
        val errorMessage = if (code == 429) {
            val retryAfterHeader = e.response()?.headers()?.get("Retry-After")
                ?: e.response()?.headers()?.get("X-Rate-Limit-Retry-After-Seconds")

            if (retryAfterHeader != null) {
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
                parseErrorBody(e)
            }
        } else {
            parseErrorBody(e)
        }

        if (code >= 500) {
            FirebaseCrashlytics.getInstance().log("Network: Server error ($code) during API call")
            FirebaseCrashlytics.getInstance().recordException(e)
        }
        
        Result.failure(ApiException(code, errorMessage, e))
    } catch (e: IOException) {
        Result.failure(NetworkException("Please check your internet connection.", e))
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        
        FirebaseCrashlytics.getInstance().log("Network: Unexpected exception during API call: ${e.message}")
        FirebaseCrashlytics.getInstance().recordException(e)
        
        val message = e.message ?: "An unexpected error occurred. Please try again."
        Result.failure(Exception(message, e))
    }
}


suspend fun <T> safeApiRequest(apiCall: suspend () -> ApiResponse<T>): Result<T> {
    return try {
        val response = apiCall()
        if (response.success) {
            val data = response.data

            if (data != null) {
                Result.success(data)
            } else {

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
        if (e is kotlinx.coroutines.CancellationException) throw e
        
        FirebaseCrashlytics.getInstance().log("Network: Unexpected exception during safeApiRequest: ${e.message}")
        FirebaseCrashlytics.getInstance().recordException(e)
        
        val message = e.message ?: "An unexpected error occurred. Please try again."
        Result.failure(Exception(message))
    }
}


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
        if (e is kotlinx.coroutines.CancellationException) throw e
        
        FirebaseCrashlytics.getInstance().log("Network: Unexpected exception during safeApiMessage: ${e.message}")
        FirebaseCrashlytics.getInstance().recordException(e)
        
        val message = e.message ?: "An unexpected error occurred. Please try again."
        Result.failure(Exception(message))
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
