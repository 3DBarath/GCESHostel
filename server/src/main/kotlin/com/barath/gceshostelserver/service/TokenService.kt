package com.barath.gceshostelserver.service

import com.barath.common.dto.*
import com.barath.common.exception.ResourceNotFoundException
import com.barath.gceshostelserver.repository.MenuTokenRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.findByIdOrNull
import com.barath.gceshostelserver.repository.getStudentForUpdate
import com.barath.gceshostelserver.util.TokenLockUtil
import com.barath.gceshostelserver.util.withLockStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate

import com.barath.gceshostelserver.repository.StudentTokenHistoryRepository

@Service
class TokenService(
    private val menuTokenRepository: MenuTokenRepository,
    private val userRepository: UserRepository,
    private val studentTokenHistoryRepository: StudentTokenHistoryRepository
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
                request.tokenName.trim()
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

    @Transactional
    fun updateToken(request: TokenRequest): MessageResponse {
        // PESSIMISTIC_WRITE lock serializes concurrent subscription updates per
        // student so two requests can't both insert the same join-table row.
        val student = userRepository.getStudentForUpdate(request.id)

        val tokenId = request.tokenId
            ?: return MessageResponse("Update Fail")

        val token = menuTokenRepository.findByIdOrNull(tokenId)
            ?: throw ResourceNotFoundException("Token", tokenId.toString())

        if (token.isHalted && request.isToken) {
            return MessageResponse("This token is currently halted by administration")
        }

        // Check token lock: prevent updates once the closing deadline has passed
        if (TokenLockUtil.isTokenLocked(token)) {
            val closing = TokenLockUtil.describeClosing(token)
            return MessageResponse("Token update locked: Booking for this token closed on $closing")
        }

        val active = student.activeTokens.toMutableSet()
        if (request.isToken) {
            active.add(token)
        } else {
            active.removeIf { it.id == tokenId }
        }
        student.activeTokens = active

        val permanent = student.permanentTokens.toMutableList()
        val tokenKey = tokenId.toString()
        if (request.isAlwaysToken) {
            if (!permanent.contains(tokenKey)) permanent.add(tokenKey)
        } else {
            permanent.remove(tokenKey)
        }
        student.permanentTokens = permanent.toMutableSet()

        userRepository.save(student)
        return MessageResponse(message = "Updated token subscription", success = true)
    }
}
