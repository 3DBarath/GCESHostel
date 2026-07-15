package com.barath.gceshostel.domain.usecase

import com.barath.gceshostel.ui.screen.token.TokenItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class GetAvailableTokensUseCase @Inject constructor(
    private val getWeeklyMenuUseCase: GetWeeklyMenuUseCase
) {
    operator fun invoke(): Flow<List<TokenItem>> {
        return getWeeklyMenuUseCase().map { weeklyMenu ->
            if (weeklyMenu.isEmpty()) {
                emptyList()
            } else {
                val tokens = mutableListOf<TokenItem>()


                weeklyMenu.forEach { menuDto ->
                    menuDto.tokens.forEach { tokenDto ->
                        tokens.add(
                            TokenItem(
                                key = tokenDto.id.toString(),
                                label = tokenDto.name,
                                day = tokenDto.day,
                                isHalted = tokenDto.isHalted,
                                isLocked = tokenDto.isLocked
                            )
                        )
                    }
                }





                tokens
            }
        }
    }
}
