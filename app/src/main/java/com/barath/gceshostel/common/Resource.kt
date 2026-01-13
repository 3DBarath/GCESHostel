package com.barath.gceshostel.common

sealed class Resource<out T> {
    data class Success<out T>(val data: T) : Resource<T>()
    data class Failure<out T>(val message: T) : Resource<Nothing>()
    data object Loading : Resource<Nothing>()
}