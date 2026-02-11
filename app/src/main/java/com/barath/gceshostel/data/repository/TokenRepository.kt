package com.barath.gceshostel.data.repository

import com.barath.common.dto.TokenItemDTO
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
        
        // 1. Try cache first (unless force refresh)
        if (!forceRefresh) {
            val cached = sessionManager.getCache<List<TokenItemDTO>>(cacheKey).firstOrNull()
            if (cached != null) {
                return Result.success(cached)
            }
        }
        
        // 2. Fetch from API
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.getAvailableTokens(date)
            if (response.success && response.data != null) {
                // 3. Update cache
                sessionManager.saveCache(cacheKey, response.data!!.tokens, ttlMinutes = 10)
                response.data!!.tokens
            } else {
                throw Exception(response.message)
            }
        }
    }


    suspend fun getWeeklyTokens(forceRefresh: Boolean = false): Result<List<TokenItemDTO>> {
        val cacheKey = "tokens_weekly"
        
        // 1. Try cache first (unless force refresh)
        if (!forceRefresh) {
            val cached = sessionManager.getCache<List<TokenItemDTO>>(cacheKey).firstOrNull()
            if (cached != null) {
                return Result.success(cached)
            }
        }
        
        // 2. Fetch from API
        return com.barath.gceshostel.data.cloud.safeApiCall {
            val response = apiService.getWeeklyTokens()
            if (response.success && response.data != null) {
                sessionManager.saveCache(cacheKey, response.data!!.tokens, ttlMinutes = 10)
                response.data!!.tokens
            } else {
                throw Exception(response.message)
            }
        }
    }
}

