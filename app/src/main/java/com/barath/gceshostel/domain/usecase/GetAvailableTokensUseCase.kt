package com.barath.gceshostel.domain.usecase

import com.barath.gceshostel.data.repository.TokenRepository
import com.barath.gceshostel.ui.screen.token.TokenItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

class GetAvailableTokensUseCase @Inject constructor(
    private val tokenRepository: TokenRepository
) {
    operator fun invoke(): Flow<List<TokenItem>> = flow {
        val result = tokenRepository.getWeeklyTokens()
        val tokens = result.getOrNull() ?: emptyList()
        emit(tokens.map { dto ->
            TokenItem(
                key = dto.id.toString(),
                label = dto.name,
                day = dto.day,
                isHalted = dto.isHalted,
                isLocked = dto.isLocked
            )
        })
    }
}
