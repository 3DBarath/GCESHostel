package com.barath.gceshostelserver.service

import com.barath.common.dto.*
import com.barath.common.exception.ResourceNotFoundException
import com.barath.gceshostelserver.repository.MenuTokenRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.findByIdOrNull
import com.barath.gceshostelserver.repository.getStudentOrThrow
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate

@Service
class TokenService(
    private val menuTokenRepository: MenuTokenRepository,
    private val userRepository: UserRepository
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
                    day = token.day
                )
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
                day = token.day
            )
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

        val active = student.activeTokens.toMutableSet()
        if (request.isToken) {
            active.removeIf { it.day == token.day && it.mealTime == token.mealTime }
            active.add(token)
        } else {
            active.removeIf { it.id == tokenId }
        }
        student.activeTokens = active

        val permanent = student.permanentTokens.toMutableList()
        val tokenKey = tokenId.toString()
        if (request.isAlwaysToken) {
            val sameSlotTokens = menuTokenRepository.findByDayAndMealTime(token.day, token.mealTime)
            val sameSlotTokenIds = sameSlotTokens.map { it.id.toString() }
            permanent.removeAll(sameSlotTokenIds)
            permanent.add(tokenKey)
        } else {
            permanent.remove(tokenKey)
        }
        student.permanentTokens = permanent.toMutableSet()

        userRepository.save(student)
        return MessageResponse(message = "Updated token subscription", success = true)
    }
}
