package com.barath.gceshostel.data.repository

import com.barath.common.dto.TokenItemDTO
import com.barath.common.dto.TokenStatsResponse
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.data.local.SessionManager
import kotlinx.coroutines.flow.firstOrNull
import javax.inject.Inject

class TokenRepository @Inject constructor(
    private val apiService: ApiService,
    private val sessionManager: SessionManager
) {
    suspend fun getAvailableTokens(date: String, forceRefresh: Boolean = false): Result<List<TokenItemDTO>> {
        val cacheKey = "tokens_$date"

        if (!forceRefresh) {
            val cached = sessionManager.getCache<List<TokenItemDTO>>(cacheKey).firstOrNull()
            if (cached != null) {
                val localVersion = sessionManager.getLocalTokenVersion()
                try {
                    val serverVersion = apiService.getTokenVersion().data ?: -1
                    if (serverVersion <= localVersion) {
                        return Result.success(cached)
                    }
                    // Version changed — update local and fall through to refetch
                    sessionManager.setLocalTokenVersion(serverVersion)
                } catch (_: Exception) {
                    // Version check failed — serve cached data
                    return Result.success(cached)
                }
            }
        }

        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.getAvailableTokens(date)
            if (response.success && response.data != null) {
                sessionManager.saveCache(cacheKey, response.data!!.tokens, ttlMinutes = 10)
                // Ensure local version is set after fetch
                if (sessionManager.getLocalTokenVersion() < 0) {
                    try {
                        val sv = apiService.getTokenVersion().data ?: -1
                        if (sv > 0) sessionManager.setLocalTokenVersion(sv)
                    } catch (_: Exception) { }
                }
                response.data!!.tokens
            } else {
                throw Exception(response.message)
            }
        }
    }


    suspend fun getWeeklyTokens(forceRefresh: Boolean = false): Result<List<TokenItemDTO>> {
        val cacheKey = "tokens_weekly"

        if (!forceRefresh) {
            val cached = sessionManager.getCache<List<TokenItemDTO>>(cacheKey).firstOrNull()
            if (cached != null) {
                val localVersion = sessionManager.getLocalTokenVersion()
                try {
                    val serverVersion = apiService.getTokenVersion().data ?: -1
                    if (serverVersion <= localVersion) {
                        return Result.success(cached)
                    }
                    sessionManager.setLocalTokenVersion(serverVersion)
                } catch (_: Exception) {
                    return Result.success(cached)
                }
            }
        }

        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.getWeeklyTokens()
            if (response.success && response.data != null) {
                sessionManager.saveCache(cacheKey, response.data!!.tokens, ttlMinutes = 10)
                if (sessionManager.getLocalTokenVersion() < 0) {
                    try {
                        val sv = apiService.getTokenVersion().data ?: -1
                        if (sv > 0) sessionManager.setLocalTokenVersion(sv)
                    } catch (_: Exception) { }
                }
                response.data!!.tokens
            } else {
                throw Exception(response.message)
            }
        }
    }

    suspend fun getTokenStats(date: String?, forceRefresh: Boolean = false): Result<TokenStatsResponse> {
        val cacheKey = "token_stats_${date ?: "tomorrow"}"

        if (!forceRefresh) {
            val cached = sessionManager.getCache<TokenStatsResponse>(cacheKey).firstOrNull()
            if (cached != null) {
                return Result.success(cached)
            }
        }

        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.getTokenStats(date)
            if (response.success && response.data != null) {
                sessionManager.saveCache(cacheKey, response.data!!, ttlMinutes = 5)
                response.data!!
            } else {
                throw Exception(response.message)
            }
        }
    }

    suspend fun toggleHaltToken(tokenId: Long, halted: Boolean): Result<com.barath.common.dto.MessageResponse> {
        return com.barath.gceshostel.data.cloud.safeApiCall {
            apiService.toggleHaltToken(tokenId, halted)
        }
    }
}

