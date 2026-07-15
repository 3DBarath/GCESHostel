package com.barath.gceshostelserver.service

import com.barath.common.dto.*
import com.barath.common.exception.ResourceNotFoundException
import com.barath.gceshostelserver.repository.MenuTokenRepository
import com.barath.gceshostelserver.repository.SystemSettingsRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.findByIdOrNull
import com.barath.gceshostelserver.repository.getStudentOrThrow
import com.barath.gceshostelserver.util.TokenLockUtil
import com.barath.gceshostelserver.util.withLockStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate

@Service
class TokenService(
    private val menuTokenRepository: MenuTokenRepository,
    private val userRepository: UserRepository,
    private val systemSettingsRepository: SystemSettingsRepository
) {

    @Transactional(readOnly = true)
    fun getAvailableTokens(date: String): AvailableTokensResponse {
        val localDate = LocalDate.parse(date)
        val dayOfWeek = localDate.dayOfWeek.name

        val allTokens = MealTime.entries.flatMap { mealTime ->
            menuTokenRepository.findByDayAndMealTime(dayOfWeek, mealTime).map { token ->
                TokenItemDTO(
                    id = token.id,
                    name = token.tokenName,
                    mealType = token.mealTime.name,
                    day = token.day,
                    isHalted = token.isHalted
                ).withLockStatus(systemSettingsRepository)
            }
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
            ).withLockStatus(systemSettingsRepository)
        }
        return AvailableTokensResponse("WEEKLY", allTokens)
    }

    @Transactional(readOnly = true)
    fun getTokenSubscribers(request: ViewTokenRequest): ViewTokenResponse {
        val names = userRepository.getSubscriberNames(
            request.year,
            request.dept,
            request.gender,
            request.tokenName.trim()
        )
        if (names.isEmpty()) {
            return ViewTokenResponse(message = "No one wants ${request.tokenName}")
        }
        return ViewTokenResponse(message = "Data Loaded", success = true, data = names.map { SQLToken(name = it) })
    }

    @Transactional(readOnly = true)
    fun getTokenSubscribersByYearDept(request: ViewTokenRequest): ViewTokenResponse {
        val names = userRepository.getTokenNameListByYearAndDept(
            request.year,
            request.dept,
            request.gender,
            request.tokenName.trim()
        )
        if (names.isEmpty()) return ViewTokenResponse(message = "No one wants ${request.tokenName}")
        return ViewTokenResponse(message = "Data Loaded", success = true, data = names.map { SQLToken(name = it) })
    }

    @Transactional
    fun updateToken(request: TokenRequest): MessageResponse {
        val student = userRepository.getStudentOrThrow(request.id)

        val tokenId = request.tokenId
            ?: return MessageResponse("Update Fail")

        val token = menuTokenRepository.findByIdOrNull(tokenId)
            ?: throw ResourceNotFoundException("Token", tokenId.toString())

        if (token.isHalted) {
            return MessageResponse("This token is currently halted by administration")
        }

        // Check token lock: prevent updates within the lock period
        if (TokenLockUtil.isTokenLocked(token.day, systemSettingsRepository)) {
            val lockDays = TokenLockUtil.getTokenLockDays(systemSettingsRepository)
            return MessageResponse("Token update locked: Cannot modify token within $lockDays days of the meal date")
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
