package com.barath.gceshostel.domain.usecase

import com.barath.gceshostel.data.usecase.GetWeeklyMenuUseCase
import com.barath.gceshostel.ui.screen.token.TokenItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class GetAvailableTokensUseCase @Inject constructor(
    private val getWeeklyMenuUseCase: GetWeeklyMenuUseCase
) {
    operator fun invoke(): Flow<List<TokenItem>> {
        return getWeeklyMenuUseCase().map { weeklyMenu ->
             if (weeklyMenu.isNullOrEmpty()) {
                emptyList()
            } else {
                 val tokens = mutableListOf<TokenItem>()
                 
                 // Extract all tokens from the weekly menu
                 weeklyMenu.forEach { menuDto ->
                     menuDto.tokens.forEach { tokenDto ->
                         tokens.add(
                             TokenItem(
                                 key = tokenDto.id.toString(),
                                 label = tokenDto.name,
                                 day = tokenDto.day
                             )
                         )
                     }
                 }
                 
                 // Distinct by ID to avoid duplicates maybe?
                 // The requirement is "available tokens from local weekly menu".
                 // In the server update, we included ALL tokens for that meal type row.
                 
                 tokens
            }
        }
    }
}
