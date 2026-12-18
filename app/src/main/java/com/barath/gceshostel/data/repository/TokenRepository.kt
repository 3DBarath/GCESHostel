package com.barath.gceshostel.data.repository

import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.barath.common.dto.TokenItemDTO
import com.barath.common.dto.TokenStatsResponse
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.data.local.SessionManager
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

class TokenRepository @Inject constructor(
    private val apiService: ApiService,
    private val sessionManager: SessionManager
) {
    private val mutex = Mutex()

    private suspend fun fetchTokens(
        cacheKey: String,
        forceRefresh: Boolean,
        fetcher: suspend () -> com.barath.common.dto.ApiResponse<com.barath.common.dto.AvailableTokensResponse>
    ): Result<List<TokenItemDTO>> {
        if (!forceRefresh) {
            val cached = sessionManager.getCache<List<TokenItemDTO>>(cacheKey).firstOrNull()
            if (cached != null) {
                val localVersion = sessionManager.getLocalTokenVersion()
                try {
                    val serverVersion = apiService.getTokenVersion().data ?: -1
                    if (serverVersion <= localVersion) return Result.success(cached)
                } catch (e: Exception) {
                    runCatching { FirebaseCrashlytics.getInstance().recordException(e) }
                    return Result.success(cached)
                }
            }
        }
        return mutex.withLock {
            com.barath.gceshostel.data.cloud.safeApiCall {
                val response = fetcher()
                if (response.success && response.data != null) {
                    sessionManager.saveCache(cacheKey, response.data!!.tokens, ttlMinutes = 10)
                    try {
                        val sv = apiService.getTokenVersion().data ?: -1
                        if (sv > 0) sessionManager.setLocalTokenVersion(sv)
                    } catch (e: Exception) { runCatching { FirebaseCrashlytics.getInstance().recordException(e) } }
                    response.data!!.tokens
                } else throw Exception(response.message ?: "Failed to fetch tokens")
            }
        }
    }

    suspend fun getAvailableTokens(date: String, forceRefresh: Boolean = false): Result<List<TokenItemDTO>> =
        fetchTokens("tokens_$date", forceRefresh) { apiService.getAvailableTokens(date) }

    suspend fun getWeeklyTokens(forceRefresh: Boolean = false): Result<List<TokenItemDTO>> =
        fetchTokens("tokens_weekly", forceRefresh) { apiService.getWeeklyTokens() }

    suspend fun getTokenStats(date: String?, forceRefresh: Boolean = false): Result<TokenStatsResponse> {
        val cacheKey = "token_stats_${date ?: "tomorrow"}"
        if (!forceRefresh) {
            val cached = sessionManager.getCache<TokenStatsResponse>(cacheKey).firstOrNull()
            if (cached != null) return Result.success(cached)
        }
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.getTokenStats(date)
            if (response.success && response.data != null) {
                sessionManager.saveCache(cacheKey, response.data!!, ttlMinutes = 5)
                response.data!!
            } else throw Exception(response.message)
        }
    }

    /** Today's mess reduction lock of the signed-in student (never cached: it changes by date). */
    suspend fun getMessReductionLock(): Result<com.barath.common.dto.MessReductionLock> =
        com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.getMessReductionLock()
            if (response.success && response.data != null) response.data!!
            else throw Exception(response.message ?: "Could not check the mess reduction")
        }

    /** The signed-in student's tokens month by month, newest first. */
    suspend fun getMyTokenHistory(months: Int = 12): Result<List<com.barath.common.dto.TokenHistoryMonth>> =
        com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.getMyTokenHistory(months)
            if (response.success && response.data != null) response.data!!
            else throw Exception(response.message ?: "Could not load your token history")
        }

    suspend fun toggleHaltToken(tokenId: Long, halted: Boolean): Result<com.barath.common.dto.MessageResponse> =
        com.barath.gceshostel.data.cloud.safeApiCall { apiService.toggleHaltToken(tokenId, halted) }

    suspend fun updateTokenClosingTime(tokenId: Long, closingDay: String?, closingTime: String?): Result<com.barath.common.dto.ApiResponse<String>> =
        com.barath.gceshostel.data.cloud.safeApiCall {
            apiService.updateTokenClosingTime(tokenId, com.barath.common.dto.UpdateTokenClosingRequest(closingDay, closingTime))
        }
}
