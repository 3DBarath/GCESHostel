package com.barath.gceshostel.data.cloud

import com.barath.common.dto.ApiResponse
import retrofit2.HttpException
import java.io.IOException


suspend fun <T> safeApiCall(apiCall: suspend () -> T): Result<T> {
    return try {
        val response = apiCall()






        Result.success(response)
    } catch (e: HttpException) {
        if (e.code() == 429) {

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
                parseErrorBody(e)
            }
            Result.failure(Exception(message))
        } else {
            val errorMessage = parseErrorBody(e)
            Result.failure(Exception(errorMessage))
        }
    } catch (e: IOException) {

        Result.failure(Exception("Please check your internet connection."))
    } catch (e: Exception) {

        if (e is kotlinx.coroutines.CancellationException) throw e


        val message = e.message ?: "An unexpected error occurred. Please try again."
        Result.failure(Exception(message))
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
