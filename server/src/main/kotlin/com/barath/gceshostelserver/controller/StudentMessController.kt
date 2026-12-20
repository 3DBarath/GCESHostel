package com.barath.gceshostelserver.controller

import com.barath.common.dto.ApiResponse
import com.barath.common.dto.MessReductionLock
import com.barath.common.dto.TokenHistoryMonth
import com.barath.common.dto.TokenMonthCount
import com.barath.common.exception.PermissionDeniedException
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.security.CurrentUserId
import com.barath.gceshostelserver.service.messreduction.MessReductionAwayService
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.time.YearMonth

/** What a student sees about their own mess use: the reduction lock and their token history. */
@RestController
@RequestMapping("/api/student")
class StudentMessController(
    private val userRepository: UserRepository,
    private val awayService: MessReductionAwayService,
    private val jdbc: NamedParameterJdbcTemplate
) {

    /** Whether attendance, tokens and meals are closed today by an approved mess reduction. */
    @GetMapping("/mess-reduction-lock")
    fun lock(@CurrentUserId userId: String): ResponseEntity<ApiResponse<MessReductionLock>> {
        requireStudent(userId)
        val p = awayService.lockFor(userId)
        val body = if (p == null) MessReductionLock(locked = false)
        else MessReductionLock(
            locked = true,
            leaveDate = p.leaveDate.toString(),
            backOn = p.backOn.toString(),
            message = awayService.lockMessage(p, "Attendance, reviews, tokens and meal changes")
        )
        return ResponseEntity.ok(ApiResponse(success = true, data = body))
    }

    /**
     * The student's tokens month by month, newest first, split by token type
     * (the types the mess head created; nothing is fixed here).
     */
    @GetMapping("/tokens/history")
    fun tokenHistory(
        @CurrentUserId userId: String,
        @RequestParam(required = false, defaultValue = "12") months: Int
    ): ResponseEntity<ApiResponse<List<TokenHistoryMonth>>> {
        requireStudent(userId)
        val span = months.coerceIn(1, 36)
        val from = YearMonth.now(MessReductionAwayService.IST).minusMonths((span - 1).toLong()).atDay(1)
        val rows = jdbc.query(
            """SELECT to_char(date, 'YYYY-MM') AS month, TRIM(token_name) AS name, COUNT(*) AS n
               FROM student_token_history
               WHERE student_id = :id AND date >= :from AND token_name IS NOT NULL AND TRIM(token_name) <> ''
               GROUP BY 1, 2""",
            MapSqlParameterSource().addValue("id", userId).addValue("from", from)
        ) { rs, _ -> Triple(rs.getString("month"), rs.getString("name"), rs.getInt("n")) }
        val result = rows.groupBy { it.first }
            .map { (month, list) ->
                TokenHistoryMonth(
                    month = month,
                    total = list.sumOf { it.third },
                    tokens = list.map { TokenMonthCount(it.second, it.third) }.sortedWith(compareByDescending<TokenMonthCount> { it.count }.thenBy { it.name })
                )
            }
            .sortedByDescending { it.month }
        return ResponseEntity.ok(ApiResponse(success = true, data = result))
    }

    private fun requireStudent(userId: String) {
        if (userRepository.findById(userId).orElse(null) !is StudentEntity) {
            throw PermissionDeniedException("Only students have this")
        }
    }
}
