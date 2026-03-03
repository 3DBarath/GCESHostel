package com.barath.gceshostel.domain.usecase

import com.barath.common.dto.WeeklyMenuDto
import com.barath.gceshostel.data.local.SessionManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNotNull
import javax.inject.Inject

class GetWeeklyMenuUseCase @Inject constructor(private val sessionManager: SessionManager) {
    operator fun invoke(): Flow<List<WeeklyMenuDto>> {
        return sessionManager.getWeeklyMenu().filterNotNull()
    }
}