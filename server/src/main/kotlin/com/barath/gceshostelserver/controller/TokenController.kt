package com.barath.gceshostelserver.controller

import com.barath.common.dto.*
import com.barath.common.exception.ResourceNotFoundException
import com.barath.gceshostelserver.data.entity.SystemSettingsEntity
import com.barath.gceshostelserver.repository.MenuTokenRepository
import com.barath.gceshostelserver.repository.SystemSettingsRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.findByIdOrNull
import com.barath.gceshostelserver.repository.getStudentOrThrow
import org.springframework.http.ResponseEntity
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

@RestController
@RequestMapping("/api")
class TokenController(
    private val menuTokenRepository: MenuTokenRepository,
    private val userRepository: UserRepository,
    private val studentTokenHistoryRepository: com.barath.gceshostelserver.repository.StudentTokenHistoryRepository,
    private val systemSettingsRepository: SystemSettingsRepository
) {

    private fun getTokenLockDays(): Int {
        return systemSettingsRepository.findById("GLOBAL")
            .orElse(SystemSettingsEntity())
            .tokenLockDay
    }

    private fun fetchTokenVersion(): Int {
        return systemSettingsRepository.findById("GLOBAL")
            .orElse(SystemSettingsEntity())
            .tokenVersion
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

    @GetMapping("/tokens/available")
    fun getAvailableTokens(@RequestParam date: String): ResponseEntity<ApiResponse<AvailableTokensResponse>> {
        val localDate = LocalDate.parse(date)
        val dayOfWeek = localDate.dayOfWeek.name

        println("Debug: Fetching tokens for Date: $date, Day: $dayOfWeek")
        val allTokens = MealTime.entries.flatMap { mealTime ->
            val tokens = menuTokenRepository.findByDayAndMealTime(dayOfWeek, mealTime)
            println("Debug: Found ${tokens.size} tokens for $mealTime")
            tokens.map { token ->
                TokenItemDTO(
                    id = token.id,
                    name = token.tokenName,
                    mealType = token.mealTime.name,
                    day = token.day,
                    isHalted = token.isHalted
                ).withLockStatus()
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
                day = token.day,
                isHalted = token.isHalted
            ).withLockStatus()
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

    @Transactional
    @PostMapping("/update_token")
    fun updateToken(@RequestBody request: TokenRequest): ResponseEntity<MessageResponse> {
        val student = userRepository.getStudentOrThrow(request.id)

        val tokenId = request.tokenId
        if (tokenId != null) {
            val token = menuTokenRepository.findByIdOrNull(tokenId)
                ?: throw ResourceNotFoundException("Token", tokenId.toString())

            if (token.isHalted) {
                return ResponseEntity.badRequest().body(MessageResponse("This token is currently halted by administration"))
            }

            // Check token lock: prevent updates within the lock period
            if (isTokenLocked(token.day)) {
                val lockDays = getTokenLockDays()
                return ResponseEntity.badRequest().body(
                    MessageResponse("Token update locked: Cannot modify token within $lockDays days of the meal date")
                )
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
            return ResponseEntity.ok(MessageResponse(message = "Updated token subscription", success = true))
        }
        return ResponseEntity.ok(MessageResponse("Update Fail"))
    }

    @PostMapping("/admin/tokens/{id}/toggle-halt")
    @Transactional
    fun toggleHaltToken(
        @PathVariable id: Long,
        @RequestParam halted: Boolean
    ): ResponseEntity<MessageResponse> {
        val token = menuTokenRepository.findByIdOrNull(id)
            ?: throw ResourceNotFoundException("Token", id.toString())
        token.isHalted = halted
        menuTokenRepository.save(token)

        // Increment token version to trigger client cache refresh
        val settings = systemSettingsRepository.findById("GLOBAL")
            .orElse(SystemSettingsEntity())
        settings.tokenVersion = settings.tokenVersion + 1
        systemSettingsRepository.save(settings)

        return ResponseEntity.ok(MessageResponse(message = "Token status updated successfully", success = true))
    }

    @GetMapping("/tokens/version")
    fun getTokenVersion(): ResponseEntity<ApiResponse<Int>> {
        val version = fetchTokenVersion()
        return ResponseEntity.ok(ApiResponse(success = true, data = version))
    }

    @GetMapping("/tokens/stats")
    fun getTokenStats(@RequestParam(required = false) date: String?): ResponseEntity<ApiResponse<TokenStatsResponse>> {
        val now = java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Kolkata"))
        val targetDate = if (date != null) LocalDate.parse(date) else {
            val isAfterNoon = now.hour >= 12
            if (isAfterNoon) now.toLocalDate().plusDays(2) else now.toLocalDate().plusDays(1)
        }
        val dayOfWeek = targetDate.dayOfWeek.name

        val rows = userRepository.findActiveTokenDetailsByDay(dayOfWeek)
        val groupedByToken = rows.groupBy { it[3] as String }
        val statsItems = groupedByToken.map { (tokenName, studentRows) ->
            val total = studentRows.size.toLong()
            val male = studentRows.count { (it[0] as String).equals("MALE", ignoreCase = true) }.toLong()
            val female = total - male
            val yearBreakdown = studentRows.groupBy { it[1] as Int }
                .mapValues { it.value.size.toLong() }
            val classBreakdown = studentRows.groupBy { "${it[1] as Int} ${it[2] as String}" }
                .mapValues { it.value.size.toLong() }

            TokenStatsItem(
                tokenName = tokenName,
                totalCount = total,
                maleCount = male,
                femaleCount = female,
                yearBreakdown = yearBreakdown,
                classBreakdown = classBreakdown
            )
        }

        val dayName = targetDate.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH)
        val planLabel = "$dayName's Plan"

        return ResponseEntity.ok(
            ApiResponse(
                success = true,
                data = TokenStatsResponse(
                    date = targetDate.toString(),
                    dayName = planLabel,
                    stats = statsItems
                ),
                message = "Token statistics fetched successfully"
            )
        )
    }

    @GetMapping("/tokens/history")
    fun getTokenHistory(
        @RequestParam startDate: String,
        @RequestParam endDate: String
    ): ResponseEntity<ApiResponse<List<com.barath.gceshostelserver.data.entity.StudentTokenHistoryEntity>>> {
        val start = LocalDate.parse(startDate)
        val end = LocalDate.parse(endDate)
        val history = studentTokenHistoryRepository.findByDateBetween(start, end)
        return ResponseEntity.ok(
            ApiResponse(
                success = true,
                data = history,
                message = "Token history fetched successfully"
            )
        )
    }
}