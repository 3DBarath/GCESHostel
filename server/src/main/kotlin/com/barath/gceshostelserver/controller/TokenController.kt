package com.barath.gceshostelserver.controller

import com.barath.common.dto.*
import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ResourceNotFoundException
import com.barath.gceshostelserver.data.entity.SystemSettingsEntity
import com.barath.gceshostelserver.repository.MenuTokenRepository
import com.barath.gceshostelserver.repository.SystemSettingsRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.findByIdOrNull
import com.barath.gceshostelserver.repository.getStudentForUpdate
import com.barath.gceshostelserver.repository.getStudentOrThrow
import com.barath.gceshostelserver.util.TokenLockUtil
import com.barath.gceshostelserver.util.withLockStatus
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.security.CurrentUserId
import com.barath.gceshostelserver.sse.SseEmitterManager
import org.slf4j.LoggerFactory
import org.springframework.http.ResponseEntity
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.*
import jakarta.validation.Valid
import java.time.LocalDate

@RestController
@RequestMapping("/api")
class TokenController(
    private val menuTokenRepository: MenuTokenRepository,
    private val userRepository: UserRepository,
    private val studentTokenHistoryRepository: com.barath.gceshostelserver.repository.StudentTokenHistoryRepository,
    private val systemSettingsRepository: SystemSettingsRepository,
    private val sseEmitterManager: SseEmitterManager,
    private val jdbcTemplate: org.springframework.jdbc.core.JdbcTemplate,
    private val awayService: com.barath.gceshostelserver.service.messreduction.MessReductionAwayService? = null
) {

    private val log = LoggerFactory.getLogger(TokenController::class.java)

    private fun resolveEffectiveGender(currentUserId: String?, requestedGender: String?): String {
        if (currentUserId.isNullOrBlank()) return requestedGender ?: ""
        val user = userRepository.findByIdOrNull(currentUserId)
        if (user is StudentEntity && user.admin_level != "DEV_ADMIN" && user.admin_level != "HEAD") {
            return user.gender
        }
        return requestedGender ?: ""
    }

    private fun fetchTokenVersion(): Int {
        return systemSettingsRepository.findById("GLOBAL")
            .orElse(SystemSettingsEntity())
            .tokenVersion
    }

    /** Push a token_version SSE event so connected clients refetch token/lock state in near real time. */
    private fun broadcastTokenVersion(tokenId: Long, version: Int, token: com.barath.gceshostelserver.data.entity.MenuTokenEntity) {
        try {
            val payload = """{"version":$version,"tokenId":$tokenId,"isLocked":${TokenLockUtil.isTokenLocked(token)}}"""
            sseEmitterManager.broadcast("token_version", payload)
        } catch (e: Exception) {
            log.warn("Failed to broadcast token_version event: ${e.message}")
        }
    }

    private fun com.barath.gceshostelserver.data.entity.UserEntity.canSetTokenClosingTime(): Boolean {
        if (this is StudentEntity) {
            val isDevAdmin = this.admin_level == "DEV_ADMIN"
            val isHeadMale = this.admin_level == "HEAD" && this.gender.equals("MALE", ignoreCase = true)
            return isDevAdmin || isHeadMale
        }
        return false
    }

    /**
     * Self-edit is allowed except for DEV_ADMIN. A student's tokens are billed, so changing
     * *another* student's tokens is a billing correction: the hostel office only, as in
     * [StudentDetailService.updateStudentField]. Student roles never pass.
     * Fail-closed when the caller is unauthenticated.
     */
    private fun authorizeTokenEdit(requesterId: String?, targetId: String) {
        val requester = requesterId?.let { userRepository.findByIdOrNull(it) }
            ?: throw PermissionDeniedException("Authentication required to edit tokens")
        val role = requester.role ?: "NONE"
        if (requesterId.equals(targetId, ignoreCase = true)) {
            if (role == "DEV_ADMIN") {
                throw PermissionDeniedException("DEV_ADMIN cannot edit their own tokens")
            }
            return
        }
        com.barath.gceshostelserver.security.AccessPolicy.requireOffice(requester, "change another student's tokens")
    }

    @GetMapping("/tokens/available")
    fun getAvailableTokens(@RequestParam date: String): ResponseEntity<ApiResponse<AvailableTokensResponse>> {
        val localDate = LocalDate.parse(date)
        val dayOfWeek = localDate.dayOfWeek.name

        log.debug("Fetching tokens for Date: {}, Day: {}", date, dayOfWeek)
        val allTokens = MealTime.entries.flatMap { mealTime ->
            val tokens = menuTokenRepository.findByDayAndMealTime(dayOfWeek, mealTime)
            log.debug("Found {} tokens for {}", tokens.size, mealTime)
            tokens.map { token ->
                TokenItemDTO(
                    id = token.id,
                    name = token.tokenName,
                    mealType = token.mealTime.name,
                    day = token.day,
                    isHalted = token.isHalted
                ).withLockStatus(token)
            }
        }
        log.debug("Total tokens returning: {}", allTokens.size)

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
            ).withLockStatus(token)
        }

        return ResponseEntity.ok(
            ApiResponse(
                success = true,
                data = AvailableTokensResponse("WEEKLY", allTokens),
                message = "Weekly tokens fetched successfully"
            )
        )
    }

    private fun validateSubscriberAccess(currentUserId: String?, requestedYear: Int, requestedDept: String): ResponseEntity<ViewTokenResponse>? {
        if (currentUserId.isNullOrBlank()) return null
        val user = userRepository.findByIdOrNull(currentUserId) ?: return null
        if (user is StudentEntity) {
            when (user.admin_level) {
                "DEV_ADMIN", "HEAD" -> return null
                "HEAD_DEPT", "NORMAL" -> {
                    if (user.year != requestedYear || !user.dept.equals(requestedDept, ignoreCase = true)) {
                        return ResponseEntity.status(403).body(
                            ViewTokenResponse(
                                message = "Access denied. You can only view subscribers for your own class (${user.year} ${user.dept}).",
                                success = false,
                                data = emptyList()
                            )
                        )
                    }
                    return null
                }
                else -> {
                    return ResponseEntity.status(403).body(
                        ViewTokenResponse(
                            message = "Access denied. You do not have permission to view subscriber lists.",
                            success = false,
                            data = emptyList()
                        )
                    )
                }
            }
        }
        return null
    }

    @PostMapping("/get_token_subscribers")
    fun getTokenSubscribers(
        @Valid @RequestBody request: ViewTokenRequest,
        @CurrentUserId currentUserId: String? = null
    ): ResponseEntity<ViewTokenResponse> {
        val accessError = validateSubscriberAccess(currentUserId, request.year, request.dept)
        if (accessError != null) return accessError

        val now = java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Kolkata"))
        val today = now.toLocalDate()
        val parsedDate = request.date?.let {
            try { LocalDate.parse(it) } catch (e: Exception) { null }
        }
        val resolvedDate = parsedDate ?: if (request.day.isNullOrBlank()) {
            if (now.hour >= 12) today.plusDays(2) else today.plusDays(1)
        } else null

        val effectiveGender = resolveEffectiveGender(currentUserId, request.gender)

        val rows = if (resolvedDate != null && resolvedDate.isBefore(today)) {
            studentTokenHistoryRepository.findHistoricalTokenSubscribers(
                resolvedDate,
                request.year,
                request.dept,
                effectiveGender,
                request.tokenName.trim()
            )
        } else {
            val day = resolvedDate?.dayOfWeek?.name ?: request.day ?: ""
            userRepository.getTokenSubscribersWithDetails(
                request.year,
                request.dept,
                effectiveGender,
                day,
                request.tokenName.trim(),
                awayOnMealDay(resolvedDate, day)
            )
        }

        val users = rows.map { row ->
            SQLToken(
                name = row[0]?.toString() ?: "",
                registerNumber = row[1]?.toString()
            )
        }
        return ResponseEntity.ok(
            ViewTokenResponse(
                message = if (users.isEmpty()) "No one wants ${request.tokenName}" else "Data Loaded",
                success = true,
                data = users
            )
        )
    }


    @PostMapping("/get_token_by_year_dept")
    fun getTokenSubscribersByYearDept(
        @Valid @RequestBody viewTokenRequest: ViewTokenRequest,
        @CurrentUserId currentUserId: String? = null
    ): ResponseEntity<ViewTokenResponse> {
        val accessError = validateSubscriberAccess(currentUserId, viewTokenRequest.year, viewTokenRequest.dept)
        if (accessError != null) return accessError

        val now = java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Kolkata"))
        val today = now.toLocalDate()
        val parsedDate = viewTokenRequest.date?.let {
            try { LocalDate.parse(it) } catch (e: Exception) { null }
        }
        val resolvedDate = parsedDate ?: if (viewTokenRequest.day.isNullOrBlank()) {
            if (now.hour >= 12) today.plusDays(2) else today.plusDays(1)
        } else null

        val effectiveGender = resolveEffectiveGender(currentUserId, viewTokenRequest.gender)

        val rows = if (resolvedDate != null && resolvedDate.isBefore(today)) {
            studentTokenHistoryRepository.findHistoricalTokenSubscribers(
                resolvedDate,
                viewTokenRequest.year,
                viewTokenRequest.dept,
                effectiveGender,
                viewTokenRequest.tokenName.trim()
            )
        } else {
            val day = resolvedDate?.dayOfWeek?.name ?: viewTokenRequest.day ?: ""
            userRepository.getTokenSubscribersWithDetails(
                viewTokenRequest.year,
                viewTokenRequest.dept,
                effectiveGender,
                day,
                viewTokenRequest.tokenName.trim(),
                awayOnMealDay(resolvedDate, day)
            )
        }

        val users = rows.map { row ->
            SQLToken(
                name = row[0]?.toString() ?: "",
                registerNumber = row[1]?.toString()
            )
        }
        return ResponseEntity.ok(
            ViewTokenResponse(
                message = if (users.isEmpty()) "No one wants ${viewTokenRequest.tokenName}" else "Data Loaded",
                success = true,
                data = users
            )
        )
    }

    @GetMapping("/items/debug")
    fun inspectTokens(): ResponseEntity<List<com.barath.gceshostelserver.data.entity.MenuTokenEntity>> {
        return ResponseEntity.ok(menuTokenRepository.findAll())
    }

    @Transactional
    @PostMapping("/update_token")
    fun updateToken(
        @CurrentUserId requesterId: String?,
        @Valid @RequestBody request: TokenRequest
    ): ResponseEntity<MessageResponse> {
        authorizeTokenEdit(requesterId, request.id)

        val tokenId = request.tokenId ?: return ResponseEntity.ok(MessageResponse("Update Fail"))

        val token = menuTokenRepository.findByIdOrNull(tokenId)
            ?: throw ResourceNotFoundException("Token", tokenId.toString())

        if (token.isHalted && request.isToken) {
            return ResponseEntity.badRequest().body(MessageResponse("This token is currently halted by administration"))
        }

        // A student whose departure is planned cannot book meals after their last day
        // (they would not be billed for them). Cancelling is always allowed.
        if (request.isToken || request.isAlwaysToken) {
            val mealDay = token.day?.let { d -> java.time.DayOfWeek.entries.firstOrNull { it.name.equals(d.trim(), true) } }
            val leaving = jdbcTemplate.queryForList(
                "SELECT planned_last_day FROM student_hostel_stays WHERE student_id = ? AND exit_processed_at IS NULL AND planned_last_day IS NOT NULL",
                java.time.LocalDate::class.java, request.id
            ).firstOrNull()
            if (leaving != null && mealDay != null) {
                val mealDate = TokenLockUtil.getNextDateForDay(mealDay)
                if (request.isAlwaysToken || mealDate.isAfter(leaving)) {
                    return ResponseEntity.badRequest().body(
                        MessageResponse("You are leaving the hostel on $leaving. Tokens for meals after that day cannot be booked.")
                    )
                }
            }
        }

        // A student away on an approved mess reduction cannot book while away, nor
        // for a meal day they are away. Cancelling is always allowed.
        if ((request.isToken || request.isAlwaysToken) && awayService != null) {
            val mealDay = token.day?.let { d -> java.time.DayOfWeek.entries.firstOrNull { it.name.equals(d.trim(), true) } }
            val lock = awayService.lockFor(request.id)
                ?: mealDay?.let { TokenLockUtil.getNextDateForDay(it) }
                    ?.let { d -> awayService.periods(d, d, request.id).firstOrNull { it.awayOn(d) } }
            if (lock != null) {
                return ResponseEntity.badRequest().body(MessageResponse(awayService.lockMessage(lock, "Token booking")))
            }
        }

        // Check token lock: prevent updates once the closing deadline has passed
        if (TokenLockUtil.isTokenLocked(token)) {
            val closing = TokenLockUtil.describeClosing(token)
            return ResponseEntity.badRequest().body(
                MessageResponse("Token update locked: Booking for this token closed on $closing")
            )
        }

        var maxRetries = 3
        while (maxRetries > 0) {
            try {
                // PESSIMISTIC_WRITE lock serializes concurrent subscription
                // updates per student so two requests can't both insert the
                // same join-table row (student_active_tokens /
                // student_permanent_subscriptions).
                val student = userRepository.getStudentForUpdate(request.id)

                // Recheck the closing deadline on the latest token state just
                // before persisting: the HEAD may have set the deadline while
                // this request was waiting on the student lock or retrying.
                val latestToken = menuTokenRepository.findByIdForUpdate(tokenId).orElseThrow {
                    ResourceNotFoundException("Token", tokenId.toString())
                }
                if (latestToken.isHalted && request.isToken) {
                    return ResponseEntity.badRequest().body(MessageResponse("This token is currently halted by administration"))
                }
                if (TokenLockUtil.isTokenLocked(latestToken)) {
                    val closing = TokenLockUtil.describeClosing(latestToken)
                    return ResponseEntity.badRequest().body(
                        MessageResponse("Token update locked: Booking for this token closed on $closing")
                    )
                }

                val active = student.activeTokens.toMutableSet()
                if (request.isToken) {
                    active.add(latestToken)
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

                userRepository.saveAndFlush(student)
                return ResponseEntity.ok(MessageResponse(message = "Updated token subscription", success = true))
            } catch (ex: org.springframework.orm.ObjectOptimisticLockingFailureException) {
                maxRetries--
                if (maxRetries == 0) throw ex
                Thread.sleep(50)
            }
        }
        return ResponseEntity.ok(MessageResponse(message = "Updated token subscription", success = true))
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

        if (!halted) {
            // ponytail: restores daily bookings wiped by the midnight sync while halted; one-off (non-permanent) bookings lost during the halt window stay lost
            jdbcTemplate.update(
                "INSERT INTO student_active_tokens (student_id, token_id) " +
                    "SELECT sps.student_id, ? FROM student_permanent_subscriptions sps " +
                    "WHERE sps.token_key = ?::text ON CONFLICT DO NOTHING",
                id, id.toString()
            )
        }

        // Increment token version to trigger client cache refresh
        val settings = systemSettingsRepository.findById("GLOBAL")
            .orElse(SystemSettingsEntity())
        settings.tokenVersion = settings.tokenVersion + 1
        systemSettingsRepository.save(settings)

        broadcastTokenVersion(token.id, settings.tokenVersion, token)

        return ResponseEntity.ok(MessageResponse(message = "Token status updated successfully", success = true))
    }

    @PutMapping("/admin/tokens/{id}/closing-time")
    fun updateTokenClosingTime(
        @com.barath.gceshostelserver.security.CurrentUserId requesterId: String,
        @PathVariable id: Long,
        @Valid @RequestBody request: UpdateTokenClosingRequest
    ): ResponseEntity<ApiResponse<String>> {
        val admin = userRepository.findByIdOrNull(requesterId)
            ?: throw ResourceNotFoundException("User", requesterId)

        if (!admin.canSetTokenClosingTime()) {
            throw com.barath.common.exception.PermissionDeniedException(
                "Permission Denied: Only HEAD male students or DEV_ADMIN can set token closing times"
            )
        }

        val token = menuTokenRepository.findByIdOrNull(id)
            ?: throw ResourceNotFoundException("Token", id.toString())

        if (request.closingDay == null && request.closingTime == null) {
            token.closingDay = null
            token.closingTime = null
        } else {
            token.closingDay = request.closingDay?.uppercase()
            token.closingTime = request.closingTime?.let { java.time.LocalTime.parse(it) }
        }
        menuTokenRepository.save(token)

        // Bump token version so the client refreshes cached tokens & lock status
        val settings = systemSettingsRepository.findById("GLOBAL")
            .orElse(SystemSettingsEntity())
        settings.tokenVersion = settings.tokenVersion + 1
        systemSettingsRepository.save(settings)

        broadcastTokenVersion(token.id, settings.tokenVersion, token)

        return ResponseEntity.ok(
            ApiResponse(
                success = true,
                message = "Token closing time updated",
                data = TokenLockUtil.describeClosing(token)
            )
        )
    }

    @GetMapping("/tokens/version")
    fun getTokenVersion(): ResponseEntity<ApiResponse<Int>> {
        val version = fetchTokenVersion()
        return ResponseEntity.ok(ApiResponse(success = true, data = version))
    }

    @GetMapping("/tokens/stats")
    fun getTokenStats(
        @RequestParam(required = false) date: String?,
        @CurrentUserId currentUserId: String? = null
    ): ResponseEntity<ApiResponse<TokenStatsResponse>> {
        val now = java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Kolkata"))
        val targetDate = if (date != null) LocalDate.parse(date) else defaultStatsDate(now)
        val effectiveGender = resolveEffectiveGender(currentUserId, null)

        val today = now.toLocalDate()
        val rows = if (targetDate.isBefore(today)) {
            // Historical date: read the archived per-day snapshot (student_token_history),
            // which is populated each midnight from the previous day's active selections.
            studentTokenHistoryRepository.findTokenDetailsByDate(targetDate)
        } else {
            // Today or a future (upcoming bookable) date: read the current live subscriptions.
            val dayOfWeek = targetDate.dayOfWeek.name
            // Students away on an approved mess reduction that day are not counted.
            val away = awayService?.awayOn(targetDate).orEmpty()
            userRepository.findActiveTokenDetailsByDay(dayOfWeek).filter { (it.getOrNull(4) as? String) !in away }
        }

        val statsItems = buildTokenStatsItems(rows, effectiveGender)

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

    /**
     * Default target day for token stats when the client sends no date:
     * today first if it has an active (non-halted) token, otherwise the nearest
     * upcoming day that does — skipping days whose tokens are all halted.
     * Falls back to today when no token exists anywhere in the weekly cycle.
     */
    private fun defaultStatsDate(now: java.time.LocalDateTime): LocalDate {
        val today = now.toLocalDate()
        // Single query: the table holds a handful of rows, so filter in memory
        // rather than issuing one findByDay per candidate day.
        val activeDays = menuTokenRepository.findAll()
            .filter { !it.isHalted }
            .map { it.day }
            .toSet()
        for (offset in 0..6L) {
            val candidate = today.plusDays(offset)
            if (candidate.dayOfWeek.name in activeDays) {
                return candidate
            }
        }
        return today
    }

    /**
     * Builds the grouped per-token statistics (male/female, year and class breakdown) from
     * raw rows shaped as [gender, year, dept, tokenName]. This is shared by both the
     * historical (archived) and the current (live) data paths so the numbers are comparable.
     */
    /** Students away on an approved mess reduction on the meal day: left out of subscriber lists. */
    private fun awayOnMealDay(date: LocalDate?, day: String): Collection<String> {
        val service = awayService ?: return listOf("")
        val mealDate = date ?: java.time.DayOfWeek.entries.firstOrNull { it.name.equals(day.trim(), true) }
            ?.let { TokenLockUtil.getNextDateForDay(it) } ?: return listOf("")
        return com.barath.gceshostelserver.service.messreduction.MessReductionAwayService.inList(service.awayOn(mealDate))
    }

    private fun buildTokenStatsItems(rows: List<Array<Any>>, effectiveGender: String): List<TokenStatsItem> {
        val validRows = rows.filter { row ->
            val count = (row[1] as? Number)?.toInt() ?: 0
            val gender = row[0] as? String ?: ""
            count > 0 && (effectiveGender.isBlank() || gender.equals(effectiveGender, ignoreCase = true))
        }
        val groupedByToken = validRows.groupBy { it[3] as? String ?: "" }
        return groupedByToken.map { (tokenName, studentRows) ->
            val total = studentRows.size.toLong()
            val male = studentRows.count { (it[0] as? String ?: "").equals("MALE", ignoreCase = true) }.toLong()
            val female = total - male
            val yearBreakdown = studentRows.groupBy { (it[1] as? Number)?.toInt() ?: 0 }
                .filterKeys { it > 0 }
                .mapValues { it.value.size.toLong() }
            val classBreakdown = studentRows.groupBy { "${(it[1] as? Number)?.toInt() ?: 0} ${it[2] as? String ?: ""}" }
                .filterKeys { key -> (key.split(" ").firstOrNull()?.toIntOrNull() ?: 0) > 0 }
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