package com.barath.gceshostelserver.controller

import com.barath.common.dto.DailyStatusRequest
import com.barath.common.dto.DailyStatusResponse
import com.barath.common.dto.WeeklyDietPlanRequest
import com.barath.gceshostelserver.data.entity.DailyConfirmationTrackerEntity
import com.barath.gceshostelserver.data.entity.StudentDailyStatusEntity
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.data.entity.WeeklyDietPlanEntity
import com.barath.gceshostelserver.data.entity.json.DailyMeals
import com.barath.gceshostelserver.data.entity.json.WeeklyDietPlanJson
import com.barath.gceshostelserver.repository.DailyConfirmationRepository
import com.barath.gceshostelserver.repository.StudentDailyStatusRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.WeeklyDietPlanRepository
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.time.Instant
import java.time.LocalDate

@RestController
@RequestMapping("/api/smart")
class SmartFoodController(
    private val weeklyDietPlanRepository: WeeklyDietPlanRepository,
    private val studentDailyStatusRepository: StudentDailyStatusRepository,
    private val userRepository: UserRepository,
    private val dailyConfirmationRepository: DailyConfirmationRepository
) {

    @PostMapping("/weekly")
    fun updateWeeklyPlan(
        @RequestBody request: WeeklyDietPlanRequest
    ): ResponseEntity<String> {
        val userOpt = userRepository.findById(request.userId)
        if (userOpt.isEmpty) return ResponseEntity.status(404).body("User not found")

        val student = userOpt.get() as? StudentEntity ?: return ResponseEntity.status(403).body("Not a student")

        val plan = weeklyDietPlanRepository.findById(student.id).orElse(
            WeeklyDietPlanEntity(student.id, student)
        ).apply {
            mealPreferences = WeeklyDietPlanJson(
                monday = DailyMeals(request.mon_bf, request.mon_ln, request.mon_dn),
                tuesday = DailyMeals(request.tue_bf, request.tue_ln, request.tue_dn),
                wednesday = DailyMeals(request.wed_bf, request.wed_ln, request.wed_dn),
                thursday = DailyMeals(request.thu_bf, request.thu_ln, request.thu_dn),
                friday = DailyMeals(request.fri_bf, request.fri_ln, request.fri_dn),
                saturday = DailyMeals(request.sat_bf, request.sat_ln, request.sat_dn),
                sunday = DailyMeals(request.sun_bf, request.sun_ln, request.sun_dn)
            )
        }

        weeklyDietPlanRepository.save(plan)
        weeklyDietPlanRepository.save(plan)
        return ResponseEntity.ok()
            .header("Content-Type", "application/json")
            .body("\"Weekly plan updated\"")
    }

    @GetMapping("/weekly/{userId}")
    fun getWeeklyPlan(@PathVariable userId: String): ResponseEntity<WeeklyDietPlanRequest> {
        val userOpt = userRepository.findById(userId)
        if (userOpt.isEmpty) return ResponseEntity.status(404).build()

        val student = userOpt.get() as? StudentEntity ?: return ResponseEntity.status(403).build()

        val plan = weeklyDietPlanRepository.findById(student.id).orElse(
            WeeklyDietPlanEntity(student.id, student)
        )

        val p = plan.mealPreferences

        return ResponseEntity.ok(
            WeeklyDietPlanRequest(
                userId = student.id,
                mon_bf = p.monday.breakfast, mon_ln = p.monday.lunch, mon_dn = p.monday.dinner,
                tue_bf = p.tuesday.breakfast, tue_ln = p.tuesday.lunch, tue_dn = p.tuesday.dinner,
                wed_bf = p.wednesday.breakfast, wed_ln = p.wednesday.lunch, wed_dn = p.wednesday.dinner,
                thu_bf = p.thursday.breakfast, thu_ln = p.thursday.lunch, thu_dn = p.thursday.dinner,
                fri_bf = p.friday.breakfast, fri_ln = p.friday.lunch, fri_dn = p.friday.dinner,
                sat_bf = p.saturday.breakfast, sat_ln = p.saturday.lunch, sat_dn = p.saturday.dinner,
                sun_bf = p.sunday.breakfast, sun_ln = p.sunday.lunch, sun_dn = p.sunday.dinner
            )
        )
    }

    @GetMapping("/next-day/{userId}")
    fun getNextDayStatus(@PathVariable userId: String): ResponseEntity<DailyStatusResponse> {
        val userOpt = userRepository.findById(userId)
        if (userOpt.isEmpty) return ResponseEntity.status(404).build()

        val student = userOpt.get() as? StudentEntity ?: return ResponseEntity.status(403).build()

        val status = studentDailyStatusRepository.findById(student.id).orElse(
            StudentDailyStatusEntity(student.id, student)
        )

        // Get confirmation status
        val today = LocalDate.now()
        val tracker = dailyConfirmationRepository.findByUserIdAndConfirmationDate(student.id, today)

        // Logic for 12 PM Cutoff
        val now = java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Kolkata"))
        val isAfterNoon = now.hour >= 12
        val planLabel = if (isAfterNoon) "The Day After Tomorrow" else "Tomorrow's Plan"
        val planDate = if (isAfterNoon) now.toLocalDate().plusDays(2) else now.toLocalDate().plusDays(1)

        return ResponseEntity.ok(
            DailyStatusResponse(
                next_day_bf = status.next_day_bf,
                next_day_ln = status.next_day_ln,
                next_day_dn = status.next_day_dn,
                confirmationCount = tracker?.confirmationCount ?: 0,
                hasConfirmedToday = tracker != null,
                plan_label = planLabel,
                plan_date = planDate.toString()
            )
        )
    }

    @PostMapping("/next-day")
    @org.springframework.transaction.annotation.Transactional
    fun updateNextDayStatus(
        @RequestBody request: DailyStatusRequest
    ): ResponseEntity<DailyStatusResponse> {
        val userOpt = userRepository.findByIdForUpdate(request.userId)
        if (userOpt.isEmpty) return ResponseEntity.status(404).build()

        val student = userOpt.get() as? StudentEntity ?: return ResponseEntity.status(403).build()

        // Rate limit check
        val today = LocalDate.now()
        var tracker = dailyConfirmationRepository.findByUserIdAndConfirmationDate(student.id, today)

        if (tracker != null && tracker!!.confirmationCount >= 5) {
            return ResponseEntity.badRequest().body(
                DailyStatusResponse(
                    next_day_bf = false,
                    next_day_ln = false,
                    next_day_dn = false,
                    confirmationCount = 5,
                    hasConfirmedToday = true
                )
            ) // Signal limit reached, frontend should handle this but just in case
        }

        if (tracker == null) {
            tracker = DailyConfirmationTrackerEntity(
                userId = student.id,
                confirmationDate = today,
                confirmationCount = 0
            )
        }

        // Update counts
        tracker!!.confirmationCount += 1
        tracker!!.lastConfirmedAt = Instant.now()
        dailyConfirmationRepository.save(tracker!!)

        val status = studentDailyStatusRepository.findByStudentIdForUpdate(student.id).orElse(
            StudentDailyStatusEntity(student.id, student)
        ).apply {
            next_day_bf = request.next_day_bf
            next_day_ln = request.next_day_ln
            next_day_dn = request.next_day_dn
            isVerified = true
        }

        studentDailyStatusRepository.save(status)

        // Logic for 12 PM Cutoff
        val now = java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Kolkata"))
        val isAfterNoon = now.hour >= 12
        val planLabel = if (isAfterNoon) "The Day After Tomorrow" else "Tomorrow's Plan"
        val planDate = if (isAfterNoon) now.toLocalDate().plusDays(2) else now.toLocalDate().plusDays(1)

        return ResponseEntity.ok(
            DailyStatusResponse(
                next_day_bf = status.next_day_bf,
                next_day_ln = status.next_day_ln,
                next_day_dn = status.next_day_dn,
                confirmationCount = tracker!!.confirmationCount,
                hasConfirmedToday = true,
                plan_label = planLabel,
                plan_date = planDate.toString()
            )
        )
    }

    @GetMapping("/stats/tomorrow")
    fun getTomorrowStats(): ResponseEntity<com.barath.common.dto.DailyMessStatsDto> {
        val bf = studentDailyStatusRepository.countNextDayBreakfast().toLong()
        val ln = studentDailyStatusRepository.countNextDayLunch().toLong()
        val dn = studentDailyStatusRepository.countNextDayDinner().toLong()

        val bfStats = studentDailyStatusRepository.countNextDayBreakfastByGender()
        val lnStats = studentDailyStatusRepository.countNextDayLunchByGender()
        val dnStats = studentDailyStatusRepository.countNextDayDinnerByGender()

        // Verified Stats
        val bfVerifiedStats = studentDailyStatusRepository.countVerifiedNextDayBreakfastByGender()
        val lnVerifiedStats = studentDailyStatusRepository.countVerifiedNextDayLunchByGender()
        val dnVerifiedStats = studentDailyStatusRepository.countVerifiedNextDayDinnerByGender()

        val unverified = studentDailyStatusRepository.countUnverified()

        fun getCount(stats: List<Array<Any>>, gender: String): Long {
            return stats.find { it[0].toString().equals(gender, ignoreCase = true) }
                ?.get(1).toString().toLongOrNull() ?: 0L
        }

        // Totals
        val m_bf = getCount(bfStats, "MALE")
        val f_bf = getCount(bfStats, "FEMALE")
        val m_ln = getCount(lnStats, "MALE")
        val f_ln = getCount(lnStats, "FEMALE")
        val m_dn = getCount(dnStats, "MALE")
        val f_dn = getCount(dnStats, "FEMALE")

        // Verified
        val m_bf_ver = getCount(bfVerifiedStats, "MALE")
        val f_bf_ver = getCount(bfVerifiedStats, "FEMALE")
        val m_ln_ver = getCount(lnVerifiedStats, "MALE")
        val f_ln_ver = getCount(lnVerifiedStats, "FEMALE")
        val m_dn_ver = getCount(dnVerifiedStats, "MALE")
        val f_dn_ver = getCount(dnVerifiedStats, "FEMALE")

        return ResponseEntity.ok(
            com.barath.common.dto.DailyMessStatsDto(
                total_bf = bf,
                total_ln = ln,
                total_dn = dn,
                male_bf = m_bf,
                female_bf = f_bf,
                male_ln = m_ln,
                female_ln = f_ln,
                male_dn = m_dn,
                female_dn = f_dn,

                male_bf_verified = m_bf_ver,
                male_bf_auto = m_bf - m_bf_ver,
                female_bf_verified = f_bf_ver,
                female_bf_auto = f_bf - f_bf_ver,

                male_ln_verified = m_ln_ver,
                male_ln_auto = m_ln - m_ln_ver,
                female_ln_verified = f_ln_ver,
                female_ln_auto = f_ln - f_ln_ver,

                male_dn_verified = m_dn_ver,
                male_dn_auto = m_dn - m_dn_ver,
                female_dn_verified = f_dn_ver,
                female_dn_auto = f_dn - f_dn_ver,

                total_unverified = unverified
            )
        )
    }
}
