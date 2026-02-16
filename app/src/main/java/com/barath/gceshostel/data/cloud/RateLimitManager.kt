package com.barath.gceshostel.data.cloud

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton


@Singleton
class RateLimitManager @Inject constructor() {

    private val _rateLimitRemaining = MutableStateFlow<Int?>(null)
    val rateLimitRemaining: StateFlow<Int?> = _rateLimitRemaining.asStateFlow()

    private val _retryAfterSeconds = MutableStateFlow<Long?>(null)
    val retryAfterSeconds: StateFlow<Long?> = _retryAfterSeconds.asStateFlow()

    private val _isBanned = MutableStateFlow(false)
    val isBanned: StateFlow<Boolean> = _isBanned.asStateFlow()


    fun updateFromHeaders(remaining: Int?) {
        _rateLimitRemaining.value = remaining
    }

    fun updateBanStatus(retryAfter: Long?) {
        _retryAfterSeconds.value = retryAfter
        _isBanned.value = retryAfter != null && retryAfter > 0
    }


    fun clearBan() {
        _retryAfterSeconds.value = null
        _isBanned.value = false
    }


    fun isApproachingLimit(): Boolean {
        val remaining = _rateLimitRemaining.value ?: return false
        return remaining in 1..10
    }
}
