package com.barath.gceshostelserver.util

import com.barath.common.dto.TokenItemDTO
import com.barath.gceshostelserver.data.entity.SystemSettingsEntity
import com.barath.gceshostelserver.repository.SystemSettingsRepository
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

object TokenLockUtil {

    fun getTokenLockDays(repository: SystemSettingsRepository): Int {
        return repository.findById("GLOBAL")
            .orElse(SystemSettingsEntity())
            .tokenLockDay
    }

    private val asiaKolkata = ZoneId.of("Asia/Kolkata")

    fun getNextDateForDay(dayOfWeek: DayOfWeek, today: LocalDate = LocalDate.now(asiaKolkata)): LocalDate {
        var daysUntil = dayOfWeek.value - today.dayOfWeek.value
        if (daysUntil < 0) {
            daysUntil += 7
        }
        return today.plusDays(daysUntil.toLong())
    }

    fun isTokenLocked(tokenDay: String, repository: SystemSettingsRepository): Boolean {
        val lockDays = getTokenLockDays(repository)
        val dayOfWeek = try {
            DayOfWeek.valueOf(tokenDay)
        } catch (e: IllegalArgumentException) {
            return false
        }
        val today = LocalDate.now(asiaKolkata)
        val nextDate = getNextDateForDay(dayOfWeek, today)
        val daysUntil = ChronoUnit.DAYS.between(today, nextDate)
        return daysUntil < lockDays
    }

    fun addLockStatus(dto: TokenItemDTO, repository: SystemSettingsRepository): TokenItemDTO {
        return dto.copy(isLocked = isTokenLocked(dto.day, repository))
    }
}

fun TokenItemDTO.withLockStatus(repository: SystemSettingsRepository): TokenItemDTO {
    return copy(isLocked = TokenLockUtil.isTokenLocked(this.day, repository))
}
