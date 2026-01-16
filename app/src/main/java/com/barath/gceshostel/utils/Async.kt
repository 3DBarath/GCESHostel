package com.barath.gceshostel.utils


sealed class Async<out T> {
    data class Success<out T>(val data: T) : Async<T>()
    data class Failure(val message: String) : Async<Nothing>()
    data object Loading : Async<Nothing>()
}
