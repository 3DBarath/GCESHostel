package com.barath.gceshostelserver.service

import com.barath.common.dto.*
import com.barath.gceshostelserver.repository.MenuTokenRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.util.withLockStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate

import com.barath.gceshostelserver.repository.StudentTokenHistoryRepository

@Service
class TokenService(
    private val menuTokenRepository: MenuTokenRepository,
    private val userRepository: UserRepository,
    private val studentTokenHistoryRepository: StudentTokenHistoryRepository,
    private val awayService: com.barath.gceshostelserver.service.messreduction.MessReductionAwayService? = null
) {

    @Transactional(readOnly = true)
    fun getAvailableTokens(date: String): AvailableTokensResponse {
        val localDate = LocalDate.parse(date)
        val dayOfWeek = localDate.dayOfWeek.name

        val allTokens = menuTokenRepository.findByDay(dayOfWeek).map { token ->
            TokenItemDTO(
                id = token.id,
                name = token.tokenName,
                mealType = token.mealTime.name,
                day = token.day,
                isHalted = token.isHalted
            ).withLockStatus(token)
        }
        return AvailableTokensResponse(date, allTokens)
    }

    @Transactional(readOnly = true)
    fun getWeeklyTokens(): AvailableTokensResponse {
        val allTokens = menuTokenRepository.findAll().map { token ->
            TokenItemDTO(
                id = token.id,
                name = token.tokenName,
                mealType = token.mealTime.name,
                day = token.day,
                isHalted = token.isHalted
            ).withLockStatus(token)
        }
        return AvailableTokensResponse("WEEKLY", allTokens)
    }

    @Transactional(readOnly = true)
    fun getTokenSubscribers(request: ViewTokenRequest): ViewTokenResponse {
        return fetchSubscribers(request)
    }

    @Transactional(readOnly = true)
    fun getTokenSubscribersByYearDept(request: ViewTokenRequest): ViewTokenResponse {
        return fetchSubscribers(request)
    }

    private fun fetchSubscribers(request: ViewTokenRequest): ViewTokenResponse {
        val now = java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Kolkata"))
        val today = now.toLocalDate()
        val parsedDate = request.date?.let {
            try { LocalDate.parse(it) } catch (e: Exception) { null }
        }
        val resolvedDate = parsedDate ?: if (request.day.isNullOrBlank()) {
            if (now.hour >= 12) today.plusDays(2) else today.plusDays(1)
        } else null

        val rows = if (resolvedDate != null && resolvedDate.isBefore(today)) {
            studentTokenHistoryRepository.findHistoricalTokenSubscribers(
                resolvedDate,
                request.year,
                request.dept,
                request.gender,
                request.tokenName.trim()
            )
        } else {
            val day = resolvedDate?.dayOfWeek?.name ?: request.day ?: ""
            userRepository.getTokenSubscribersWithDetails(
                request.year,
                request.dept,
                request.gender,
                day,
                request.tokenName.trim(),
                // Students away on an approved mess reduction that day are not listed.
                (resolvedDate ?: java.time.DayOfWeek.entries.firstOrNull { it.name.equals(day.trim(), true) }
                    ?.let { com.barath.gceshostelserver.util.TokenLockUtil.getNextDateForDay(it) })
                    ?.let { d -> awayService?.awayOn(d) }?.let { com.barath.gceshostelserver.service.messreduction.MessReductionAwayService.inList(it) } ?: listOf("")
            )
        }

        val users = rows.map { row ->
            SQLToken(
                name = row[0]?.toString() ?: "",
                registerNumber = row[1]?.toString()
            )
        }
        return ViewTokenResponse(
            message = if (users.isEmpty()) "No one wants ${request.tokenName}" else "Data Loaded",
            success = true,
            data = users
        )
    }
}
