package com.barath.gceshostelserver.service

import com.barath.common.dto.*
import com.barath.common.exception.ResourceNotFoundException
import com.barath.gceshostelserver.data.entity.SystemSettingsEntity
import com.barath.gceshostelserver.repository.MenuTokenRepository
import com.barath.gceshostelserver.repository.SystemSettingsRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.findByIdOrNull
import com.barath.gceshostelserver.repository.getStudentOrThrow
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

@Service
class TokenService(
    private val menuTokenRepository: MenuTokenRepository,
    private val userRepository: UserRepository,
    private val systemSettingsRepository: SystemSettingsRepository
) {

    private fun getTokenLockDays(): Int {
        return systemSettingsRepository.findById("GLOBAL")
            .orElse(SystemSettingsEntity())
            .tokenLockDay
    }

    private fun getNextDateForDay(dayOfWeek: DayOfWeek): LocalDate {
        val today = LocalDate.now(ZoneId.of("Asia/Kolkata"))
        var daysUntil = dayOfWeek.value - today.dayOfWeek.value
        if (daysUntil < 0) {
            daysUntil += 7
        }
        return today.plusDays(daysUntil.toLong())
    }

    private fun isTokenLocked(tokenDay: String): Boolean {
        val lockDays = getTokenLockDays()
        val dayOfWeek = try {
            DayOfWeek.valueOf(tokenDay)
        } catch (e: IllegalArgumentException) {
            return false
        }
        val nextDate = getNextDateForDay(dayOfWeek)
        val today = LocalDate.now(ZoneId.of("Asia/Kolkata"))
        val daysUntil = ChronoUnit.DAYS.between(today, nextDate)
        return daysUntil < lockDays
    }

    private fun TokenItemDTO.withLockStatus(): TokenItemDTO {
        return copy(isLocked = isTokenLocked(this.day))
    }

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
                ).withLockStatus()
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
            ).withLockStatus()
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
        if (isTokenLocked(token.day)) {
            val lockDays = getTokenLockDays()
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
