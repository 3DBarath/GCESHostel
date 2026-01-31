package com.barath.gceshostelserver.controller

import com.barath.common.dto.*
import com.barath.gceshostelserver.data.entity.MealTime
import com.barath.gceshostelserver.repository.MenuTokenRepository
import com.barath.gceshostelserver.repository.UserRepository
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.time.LocalDate

@RestController
@RequestMapping("/api")
class TokenController(
    private val menuTokenRepository: MenuTokenRepository,
    private val userRepository: UserRepository
) {

    @GetMapping("/tokens/available")
    fun getAvailableTokens(@RequestParam date: String): ResponseEntity<ApiResponse<AvailableTokensResponse>> {
        val localDate = LocalDate.parse(date)
        val dayOfWeek = localDate.dayOfWeek.name // MONDAY, TUESDAY...

        // Fetch tokens for all meal times for this day
        println("Debug: Fetching tokens for Date: $date, Day: $dayOfWeek")
        val allTokens = MealTime.entries.flatMap { mealTime ->
            val tokens = menuTokenRepository.findByDayAndMealTime(dayOfWeek, mealTime)
            println("Debug: Found ${tokens.size} tokens for $mealTime")
            tokens.map { token ->
                TokenItemDTO(
                    id = token.id,
                    name = token.tokenName,
                    mealType = token.mealTime.name,
                    day = token.day
                )
            }
        }
        println("Debug: Total tokens returning: ${allTokens.size}")

        return ResponseEntity.ok(
            ApiResponse(
                success = true,
                data = AvailableTokensResponse(date, allTokens),
                message = "Available tokens fetched successfully"
            )
        )
    }

    @GetMapping("/tokens/weekly")
    fun getWeeklyTokens(): ResponseEntity<ApiResponse<AvailableTokensResponse>> {
        val allTokens = menuTokenRepository.findAll().map { token ->
            TokenItemDTO(
                id = token.id,
                name = token.tokenName,
                mealType = token.mealTime.name,
                day = token.day
            )
        }

        return ResponseEntity.ok(
            ApiResponse(
                success = true,
                data = AvailableTokensResponse("WEEKLY", allTokens),
                message = "Weekly tokens fetched successfully"
            )
        )
    }

    @PostMapping("/get_token_subscribers")
    fun getTokenSubscribers(@RequestBody request: ViewTokenRequest): ResponseEntity<ViewTokenResponse> {
        val names = userRepository.getSubscriberNames(
            request.year,
            request.dept,
            request.gender,
            request.tokenName.trim()
        )

        if (names.isEmpty()) {
            return ResponseEntity.ok(ViewTokenResponse(message = "No one wants ${request.tokenName}"))
        }

        val data = names.map { SQLToken(name = it) }
        return ResponseEntity.ok(ViewTokenResponse(message = "Data Loaded", success = true, data = data))
    }

    @PostMapping("/get_token_by_year_dept")
    fun getTokenSubscribersByYearDept(@RequestBody viewTokenRequest: ViewTokenRequest): ResponseEntity<ViewTokenResponse> {
        val names = userRepository.getTokenNameListByYearAndDept(
            viewTokenRequest.year,
            viewTokenRequest.dept,
            viewTokenRequest.gender,
            viewTokenRequest.tokenName.trim()
        )

        if (names.isEmpty()) return ResponseEntity.ok(ViewTokenResponse(message = "No one wants ${viewTokenRequest.tokenName}"))
        val users = names.map { SQLToken(name = it) }
        return ResponseEntity.ok(ViewTokenResponse(message = "Data Loaded", success = true, data = users))
    }

    @GetMapping("/items/debug")
    fun inspectTokens(): ResponseEntity<List<com.barath.gceshostelserver.data.entity.MenuTokenEntity>> {
        return ResponseEntity.ok(menuTokenRepository.findAll())
    }
}