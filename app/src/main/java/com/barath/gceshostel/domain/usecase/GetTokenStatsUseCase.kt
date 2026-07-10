package com.barath.gceshostel.domain.usecase

import com.barath.common.dto.TokenStatsResponse
import com.barath.gceshostel.data.repository.TokenRepository
import javax.inject.Inject

class GetTokenStatsUseCase @Inject constructor(
    private val tokenRepository: TokenRepository
) {
    suspend operator fun invoke(date: String? = null, forceRefresh: Boolean = false): Result<TokenStatsResponse> {
        return tokenRepository.getTokenStats(date, forceRefresh)
    }
}
