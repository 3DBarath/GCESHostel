package com.barath.gceshostel.ui.screen.daily_count

import com.barath.common.dto.DailyMessStatsDto
import com.barath.gceshostel.domain.repository.SmartFoodRepository
import com.barath.gceshostel.ui.common.BaseViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class ViewCountViewModel @Inject constructor(
    private val repository: SmartFoodRepository
) : BaseViewModel<DailyMessStatsDto>() {

    init {
        loadStats()
    }

    fun loadStats() {
        launchWithState {
            repository.getTomorrowStats().getOrThrow()
        }
    }
}
