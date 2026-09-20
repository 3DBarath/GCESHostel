package com.barath.gceshostel.domain.usecase

import com.barath.common.dto.TokenRequest
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import javax.inject.Inject

class UpdateTokenUseCase @Inject constructor(
    private val apiService: ApiService,
    private val sessionManager: SessionManager,
    @param:ApplicationScope private val externalScope: CoroutineScope
) {
    suspend operator fun invoke(
        id: String,
        tokenName: String,
        tokenId: Long,
        isToken: Boolean,
        isAlwaysToken: Boolean
    ): Result<String> {
        val deferred = externalScope.async {
            try {
                val response = apiService.updateToken(
                    TokenRequest(
                        id = id,
                        tokenName = tokenName,
                        tokenId = tokenId,
                        isToken = isToken,
                        isAlwaysToken = isAlwaysToken
                    )
                )
                if (response.success) {
                    // ponytail: session cache holds the *logged-in* user — only touch it on self-edit,
                    // otherwise an admin bulk-editing others corrupts their own token state
                    if (sessionManager.getUserId() == id) {
                        sessionManager.updateTokenSubscription(
                            tokenId = tokenId.toString(),
                            isTaken = isToken,
                            isAlways = isAlwaysToken
                        )
                    }
                    Result.success(response.message)
                } else {
                    Result.failure(Exception(response.message))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
        return deferred.await()
    }
}