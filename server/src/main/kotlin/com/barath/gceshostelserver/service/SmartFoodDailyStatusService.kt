package com.barath.gceshostelserver.service

import com.barath.common.dto.DailyStatusRequest
import com.barath.common.dto.DailyStatusResponse
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.data.entity.StudentDailyStatusEntity
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.repository.StudentDailyStatusRepository
import com.barath.gceshostelserver.repository.UserRepository
import org.springframework.cache.annotation.CacheEvict
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

@Service
class SmartFoodDailyStatusService(
    private val userRepository: UserRepository,
    private val studentDailyStatusRepository: StudentDailyStatusRepository,
    private val awayService: com.barath.gceshostelserver.service.messreduction.MessReductionAwayService? = null
) {

    @CacheEvict(value = ["tomorrowStats"], allEntries = true)
    @Transactional
    fun performUpdateNextDayStatus(userId: String, request: DailyStatusRequest): ResponseEntity<DailyStatusResponse> {
        val now = LocalDateTime.now(ZoneId.of("Asia/Kolkata"))
        if (now.hour == 11) {
            throw ValidationException("Verification time has ended for tomorrow's counts. Please try again after 12:00 PM.")
        }
        val userOpt = userRepository.findById(userId)
        if (userOpt.isEmpty) return ResponseEntity.status(404).build()

        val student = userOpt.get() as? StudentEntity ?: return ResponseEntity.status(403).body(null)
        awayService?.let {
            it.requireNotLocked(student.id, "Changing meals")
            it.requireNotAway(student.id, if (now.hour >= 12) now.toLocalDate().plusDays(2) else now.toLocalDate().plusDays(1), "Changing meals")
        }

        val status = studentDailyStatusRepository.findById(student.id).orElse(
            StudentDailyStatusEntity(student.id, student)
        ).apply {
            next_day_bf = request.next_day_bf
            next_day_ln = request.next_day_ln
            next_day_dn = request.next_day_dn
            isVerified = true
        }

        studentDailyStatusRepository.save(status)

        val isAfterNoon = now.hour >= 12
        val planDate = if (isAfterNoon) now.toLocalDate().plusDays(2) else now.toLocalDate().plusDays(1)
        val dayName = planDate.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        val planLabel = "$dayName's Plan"

        return ResponseEntity.ok(
            DailyStatusResponse(
                next_day_bf = status.next_day_bf,
                next_day_ln = status.next_day_ln,
                next_day_dn = status.next_day_dn,
                confirmationCount = 0,
                hasConfirmedToday = true,
                isVerified = status.isVerified,
                plan_label = planLabel,
                plan_date = planDate.toString()
            )
        )
    }
}
