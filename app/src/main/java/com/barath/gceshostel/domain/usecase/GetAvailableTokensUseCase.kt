package com.barath.gceshostel.domain.usecase

import com.barath.gceshostel.data.repository.TokenRepository
import com.barath.gceshostel.ui.screen.token.TokenItem
import javax.inject.Inject

class GetAvailableTokensUseCase @Inject constructor(
    private val tokenRepository: TokenRepository
) {
    suspend operator fun invoke(): List<TokenItem> {
        val result = tokenRepository.getWeeklyTokens()
        return result.getOrNull()?.map { dto ->
            TokenItem(
                key = dto.id.toString(),
                label = dto.name,
                day = dto.day,
                isHalted = dto.isHalted,
                isLocked = dto.isLocked,
                closingDay = dto.closingDay,
                closingTime = dto.closingTime
            )
        } ?: emptyList()
    }
}
