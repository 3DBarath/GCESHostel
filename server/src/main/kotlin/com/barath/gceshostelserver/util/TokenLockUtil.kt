package com.barath.gceshostelserver.util

import com.barath.common.dto.TokenItemDTO
import com.barath.gceshostelserver.data.entity.MenuTokenEntity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

object TokenLockUtil {

    val asiaKolkata: ZoneId = ZoneId.of("Asia/Kolkata")

    fun getNextDateForDay(dayOfWeek: DayOfWeek, today: LocalDate = LocalDate.now(asiaKolkata)): LocalDate {
        var daysUntil = dayOfWeek.value - today.dayOfWeek.value
        if (daysUntil < 0) {
            daysUntil += 7
        }
        return today.plusDays(daysUntil.toLong())
    }

    /**
     * Computes the effective closing datetime for a token's upcoming meal.
     *
     * A token locks when its meal can no longer be booked. The HEAD sets a
     * recurring weekly deadline (closingDay + closingTime). For each upcoming
     * occurrence of the token's meal weekday, the effective closing datetime is
     * the most recent (closingDay, closingTime) strictly before that meal day.
     *
     * Example: token weekday = MONDAY, closingDay = SATURDAY, closingTime = 18:00.
     * The next MONDAY meal locks at the SATURDAY 18:00 immediately before it.
     *
     * @return null when the token has no closing deadline configured (never locks)
     *         or its day/weekday cannot be parsed.
     */
    fun getEffectiveClosingDateTime(token: MenuTokenEntity): LocalDateTime? {
        val mealDay = token.day?.let { tryParse(it) } ?: return null
        val closingDay = token.closingDay?.let { tryParse(it) } ?: return null
        val closingTime = token.closingTime ?: return null

        val today = LocalDate.now(asiaKolkata)
        val mealDate = getNextDateForDay(mealDay, today)

        // Days strictly before the meal date that fall on the closing weekday.
        // 0 => closing weekday == meal weekday, so it closes a full week before.
        var daysBefore = (mealDate.dayOfWeek.value - closingDay.value + 7) % 7
        if (daysBefore == 0) {
            daysBefore = 7
        }
        val closingDate = mealDate.minusDays(daysBefore.toLong())

        return LocalDateTime.of(closingDate, closingTime)
    }

    fun isTokenLocked(token: MenuTokenEntity): Boolean {
        val closing = getEffectiveClosingDateTime(token) ?: return false
        val now = LocalDateTime.now(asiaKolkata)
        return !now.isBefore(closing)
    }

    /**
     * Returns tokens whose next lock event falls within [minMinutes, maxMinutes)
     * from now. Used by the scheduler to send "locking soon" reminders roughly
     * [minMinutes] before the closing deadline applies.
     */
    fun getClosingDeadlinesWithin(
        tokens: List<MenuTokenEntity>,
        minMinutes: Long,
        maxMinutes: Long
    ): List<Pair<LocalDateTime, MenuTokenEntity>> {
        val now = LocalDateTime.now(asiaKolkata)
        return tokens.mapNotNull { token ->
            getEffectiveClosingDateTime(token)?.let { it to token }
        }.filter { (closing, _) ->
            val lower = now.plusMinutes(minMinutes)
            val upper = now.plusMinutes(maxMinutes)
            !closing.isBefore(lower) && closing.isBefore(upper)
        }
    }

    /** e.g. "SATURDAY 18:00" or "— —" when no deadline is set. */
    fun describeClosing(token: MenuTokenEntity): String {
        val dayStr = token.closingDay
            ?.let { tryParse(it) }
            ?.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
            ?: "—"
        val timeStr = token.closingTime?.toString() ?: "—"
        return "$dayStr $timeStr"
    }

    fun withLockStatus(dto: TokenItemDTO, token: MenuTokenEntity): TokenItemDTO {
        return dto.copy(
            isLocked = isTokenLocked(token),
            closingDay = token.closingDay,
            closingTime = token.closingTime?.toString()
        )
    }

    private fun tryParse(name: String): DayOfWeek? {
        return try {
            DayOfWeek.valueOf(name.uppercase())
        } catch (e: IllegalArgumentException) {
            null
        }
    }
}

fun TokenItemDTO.withLockStatus(token: MenuTokenEntity): TokenItemDTO {
    return TokenLockUtil.withLockStatus(this, token)
}