package com.barath.gceshostel.data.usecase

import com.barath.common.dto.MessageResponse
import com.barath.common.dto.TokenRequest
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.data.local.SessionManager
import javax.inject.Inject

class UpdateTokenUseCase @Inject constructor(
    private val apiService: ApiService,
    private val sessionManager: SessionManager
) {
    suspend operator fun invoke(
        id: String,
        isToken: Boolean,
        isAlwaysToken: Boolean,
        updateEgg: Boolean
    ): String {
        try {
            val response: MessageResponse

            if (updateEgg) {
                response = apiService.updateEgg(
                    tokenRequest = TokenRequest(
                        id = id,
                        isToken = isToken,
                        isAlwaysToken = isAlwaysToken
                    )
                )
                if (response.success) {
                    sessionManager.updateEgg(isEgg = isToken, isAlwaysEgg = isAlwaysToken)
                }
                return response.message
            } else {
                response = apiService.updateChicken(
                    tokenRequest = TokenRequest(
                        id = id,
                        isToken = isToken,
                        isAlwaysToken = isAlwaysToken
                    )
                )
                if (response.success) {
                    sessionManager.updateChicken(isChicken = isToken, isAlwaysChicken = isAlwaysToken)
                }
                return response.message
            }
        } catch (e: Exception) {
            return e.message ?: "Error"
        }
    }
}