package com.barath.gceshostelserver.controller

import com.barath.common.dto.DailyStatusRequest
import com.barath.common.dto.DailyStatusResponse
import com.barath.common.dto.WeeklyDietPlanRequest
import com.barath.gceshostelserver.data.entity.StudentDailyStatusEntity
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.data.entity.WeeklyDietPlanEntity
import com.barath.gceshostelserver.data.entity.json.DailyMeals
import com.barath.gceshostelserver.data.entity.json.WeeklyDietPlanJson
import com.barath.gceshostelserver.repository.StudentDailyStatusRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.WeeklyDietPlanRepository
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import org.springframework.cache.annotation.CacheEvict
import jakarta.validation.Valid
import org.springframework.cache.annotation.Cacheable
import com.barath.common.exception.PermissionDeniedException
import com.barath.gceshostelserver.monitoring.Timed
import com.barath.gceshostelserver.security.CurrentUserId
import com.barath.gceshostelserver.service.SmartFoodDailyStatusService
import java.time.Instant
import java.time.LocalDate

@RestController
@RequestMapping("/api/smart")
class SmartFoodController(
    private val weeklyDietPlanRepository: WeeklyDietPlanRepository,
    private val studentDailyStatusRepository: StudentDailyStatusRepository,
    private val userRepository: UserRepository,
    private val dailyMessStatsRepository: com.barath.gceshostelserver.repository.DailyMessStatsRepository,
    private val messWastageRepository: com.barath.gceshostelserver.repository.MessWastageRepository,
    private val smartFoodDailyStatusService: SmartFoodDailyStatusService,
    private val awayService: com.barath.gceshostelserver.service.messreduction.MessReductionAwayService? = null
) {

    private fun resolveAuthorizedTargetId(requesterId: String, requestedUserId: String): String {
        if (requesterId == requestedUserId) return requesterId
        val requester = userRepository.findById(requesterId).orElse(null)
        val role = requester?.role ?: "NONE"
        if (role == "DEV_ADMIN" || role == "HEAD" || role == "HEAD_DEPT" || role.startsWith("STAFF_")) {
            return requestedUserId
        }
        throw PermissionDeniedException("You can only access your own food plan")
    }

    @CacheEvict(value = ["tomorrowStats"], allEntries = true)
    @PostMapping("/weekly")
    fun updateWeeklyPlan(
        @CurrentUserId currentUserId: String,
        @Valid @RequestBody request: WeeklyDietPlanRequest
    ): ResponseEntity<String> {
        val userOpt = userRepository.findById(currentUserId)
        if (userOpt.isEmpty) return ResponseEntity.status(404).body("User not found")

        val student = userOpt.get() as? StudentEntity ?: return ResponseEntity.status(403).body("Not a student")
        awayService?.requireNotLocked(student.id, "Changing the weekly meal plan")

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
        return ResponseEntity.ok()
            .header("Content-Type", "application/json")
            .body("\"Weekly plan updated\"")
    }

    @Timed
    @GetMapping("/weekly/{userId}")
    fun getWeeklyPlan(
        @CurrentUserId currentUserId: String,
        @PathVariable userId: String
    ): ResponseEntity<WeeklyDietPlanRequest> {
        val targetId = resolveAuthorizedTargetId(currentUserId, userId)
        val userOpt = userRepository.findById(targetId)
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

    @Timed
    @GetMapping("/next-day/{userId}")
    fun getNextDayStatus(
        @CurrentUserId currentUserId: String,
        @PathVariable userId: String
    ): ResponseEntity<DailyStatusResponse> {
        val targetId = resolveAuthorizedTargetId(currentUserId, userId)
        val userOpt = userRepository.findById(targetId)
        if (userOpt.isEmpty) return ResponseEntity.status(404).build()

        val student = userOpt.get() as? StudentEntity ?: return ResponseEntity.status(403).build()

        val status = studentDailyStatusRepository.findById(student.id).orElse(
            StudentDailyStatusEntity(student.id, student)
        )


        val now = java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Kolkata"))
        val isAfterNoon = now.hour >= 12
        val planDate = if (isAfterNoon) now.toLocalDate().plusDays(2) else now.toLocalDate().plusDays(1)
        val dayName = planDate.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH)
        val planLabel = "$dayName's Plan"

        return ResponseEntity.ok(
            DailyStatusResponse(
                next_day_bf = status.next_day_bf,
                next_day_ln = status.next_day_ln,
                next_day_dn = status.next_day_dn,
                confirmationCount = 0,
                hasConfirmedToday = status.isVerified,
                isVerified = status.isVerified,
                plan_label = planLabel,
                plan_date = planDate.toString()
            )
        )
    }

    @PostMapping("/next-day")
    fun updateNextDayStatus(
        @CurrentUserId currentUserId: String,
        @Valid @RequestBody request: DailyStatusRequest
    ): ResponseEntity<DailyStatusResponse> {
        var attempts = 0
        while (attempts < 3) {
            try {
                return smartFoodDailyStatusService.performUpdateNextDayStatus(currentUserId, request)
            } catch (e: org.springframework.orm.ObjectOptimisticLockingFailureException) {
                attempts++
                if (attempts >= 3) {
                    return ResponseEntity.status(409).build()
                }
                // Small sleep to avoid immediate collision
                Thread.sleep(100)
            }
        }
        return ResponseEntity.status(500).build()
    }

    @Timed
    @Cacheable(value = ["tomorrowStats"], unless = "#result == null")
    @GetMapping("/stats/tomorrow")
    fun getTomorrowStats(): ResponseEntity<com.barath.common.dto.DailyMessStatsDto> {
        // Tomorrow's count leaves out students away on an approved mess reduction that
        // day and includes those marked away today who are back tomorrow.
        // After noon the next-day choices are for the day after tomorrow (as when they are saved).
        val countNow = java.time.LocalDateTime.now(com.barath.gceshostelserver.service.messreduction.MessReductionAwayService.IST)
        val countDay = countNow.toLocalDate().plusDays(if (countNow.hour >= 12) 2 else 1)
        val aggregatedStats = studentDailyStatusRepository.getTomorrowAggregatedStatsByGender(
            com.barath.gceshostelserver.service.messreduction.MessReductionAwayService.inList(awayService?.awayOn(countDay).orEmpty()),
            com.barath.gceshostelserver.service.messreduction.MessReductionAwayService.inList(awayService?.backBy(countDay).orEmpty())
        )

        var m_bf = 0L; var f_bf = 0L
        var m_ln = 0L; var f_ln = 0L
        var m_dn = 0L; var f_dn = 0L
        
        var m_bf_ver = 0L; var f_bf_ver = 0L
        var m_ln_ver = 0L; var f_ln_ver = 0L
        var m_dn_ver = 0L; var f_dn_ver = 0L
        
        var total_unverified = 0L

        for (row in aggregatedStats) {
            if (row.size < 8) continue
            val gender = row[0]?.toString() ?: "unknown"
            val bfTotal = (row[1] as? Number)?.toLong() ?: 0L
            val lnTotal = (row[2] as? Number)?.toLong() ?: 0L
            val dnTotal = (row[3] as? Number)?.toLong() ?: 0L
            val bfVer = (row[4] as? Number)?.toLong() ?: 0L
            val lnVer = (row[5] as? Number)?.toLong() ?: 0L
            val dnVer = (row[6] as? Number)?.toLong() ?: 0L
            val unv = (row[7] as? Number)?.toLong() ?: 0L

            total_unverified += unv

            if (gender.equals("MALE", ignoreCase = true)) {
                m_bf = bfTotal; m_ln = lnTotal; m_dn = dnTotal
                m_bf_ver = bfVer; m_ln_ver = lnVer; m_dn_ver = dnVer
            } else if (gender.equals("FEMALE", ignoreCase = true)) {
                f_bf = bfTotal; f_ln = lnTotal; f_dn = dnTotal
                f_bf_ver = bfVer; f_ln_ver = lnVer; f_dn_ver = dnVer
            }
        }
        
        val bf = m_bf + f_bf
        val ln = m_ln + f_ln
        val dn = m_dn + f_dn

        val now = java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Kolkata"))
        val isAfterNoon = now.hour >= 12
        val planDate = if (isAfterNoon) now.toLocalDate().plusDays(2) else now.toLocalDate().plusDays(1)
        val dayName = planDate.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH)
        val wastage = wastageFor(planDate)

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

                total_unverified = total_unverified,
                
                plan_label = "$dayName's Plan",
                plan_date = planDate.toString(),

                bf_wastage_type = wastage.bfType,
                bf_wastage_qty = wastage.bfQty,
                ln_wastage_type = wastage.lnType,
                ln_wastage_qty = wastage.lnQty,
                dn_wastage_type = wastage.dnType,
                dn_wastage_qty = wastage.dnQty
            )
        )
    }

    @GetMapping("/stats/history")
    fun getStatsHistory(
        @RequestParam date: String
    ): ResponseEntity<com.barath.common.dto.DailyMessStatsDto> {
        val localDate = try {
            LocalDate.parse(date)
        } catch (e: Exception) {
            return ResponseEntity.badRequest().build()
        }

        val entity = dailyMessStatsRepository.findById(localDate)
            .orElse(null) ?: return ResponseEntity.notFound().build()

        val s = entity.stats
        val m = s.male
        val f = s.female
        val wastage = wastageFor(localDate)

        val dto = com.barath.common.dto.DailyMessStatsDto(
            total_bf = (m.breakfast.total + f.breakfast.total).toLong(),
            total_ln = (m.lunch.total + f.lunch.total).toLong(),
            total_dn = (m.dinner.total + f.dinner.total).toLong(),

            male_bf = m.breakfast.total.toLong(),
            female_bf = f.breakfast.total.toLong(),
            male_ln = m.lunch.total.toLong(),
            female_ln = f.lunch.total.toLong(),
            male_dn = m.dinner.total.toLong(),
            female_dn = f.dinner.total.toLong(),

            male_bf_verified = m.breakfast.verified.toLong(),
            male_bf_auto = m.breakfast.auto.toLong(),
            female_bf_verified = f.breakfast.verified.toLong(),
            female_bf_auto = f.breakfast.auto.toLong(),

            male_ln_verified = m.lunch.verified.toLong(),
            male_ln_auto = m.lunch.auto.toLong(),
            female_ln_verified = f.lunch.verified.toLong(),
            female_ln_auto = f.lunch.auto.toLong(),

            male_dn_verified = m.dinner.verified.toLong(),
            male_dn_auto = m.dinner.auto.toLong(),
            female_dn_verified = f.dinner.verified.toLong(),
            female_dn_auto = f.dinner.auto.toLong(),

            total_unverified = s.unverified.toLong(),

            plan_label = localDate.dayOfWeek.getDisplayName(
                java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH
            ) + "'s Snapshot",
            plan_date = localDate.toString(),

            bf_wastage_type = wastage.bfType,
            bf_wastage_qty = wastage.bfQty,
            ln_wastage_type = wastage.lnType,
            ln_wastage_qty = wastage.lnQty,
            dn_wastage_type = wastage.dnType,
            dn_wastage_qty = wastage.dnQty
        )

        return ResponseEntity.ok(dto)
    }

    @GetMapping("/stats/available-dates")
    fun getAvailableDates(): ResponseEntity<List<String>> {
        val dates = dailyMessStatsRepository.findAllDatesOrderedDesc()
            .map { it.toString() }
        return ResponseEntity.ok(dates)
    }

    @GetMapping("/wastage")
    fun getWastage(@RequestParam date: String): ResponseEntity<com.barath.common.dto.MessWastageDto> {
        val localDate = try {
            LocalDate.parse(date)
        } catch (e: Exception) {
            return ResponseEntity.badRequest().build()
        }
        val e = messWastageRepository.findById(localDate).orElse(null)
        return ResponseEntity.ok(
            com.barath.common.dto.MessWastageDto(
                date = localDate.toString(),
                breakfast = com.barath.common.dto.MealWastageEntry(e?.bfType ?: "NONE", e?.bfQty ?: 0),
                lunch = com.barath.common.dto.MealWastageEntry(e?.lnType ?: "NONE", e?.lnQty ?: 0),
                dinner = com.barath.common.dto.MealWastageEntry(e?.dnType ?: "NONE", e?.dnQty ?: 0)
            )
        )
    }

    @PutMapping("/wastage")
    fun saveWastage(
        @RequestBody request: com.barath.common.dto.MessWastageRequest,
        authentication: org.springframework.security.core.Authentication?
    ): ResponseEntity<com.barath.common.dto.MessWastageDto> {
        val localDate = try {
            LocalDate.parse(request.date)
        } catch (e: Exception) {
            return ResponseEntity.badRequest().build()
        }
        // Wastage/shortage is a record of what already happened: reject future days.
        if (localDate.isAfter(LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")))) {
            return ResponseEntity.badRequest().build()
        }
        fun clean(entry: com.barath.common.dto.MealWastageEntry): com.barath.common.dto.MealWastageEntry {
            val type = entry.type.uppercase().takeIf { it in setOf("NONE", "WASTAGE", "SHORTAGE") } ?: "NONE"
            val qty = if (type == "NONE") 0 else entry.qty.coerceIn(0, 100000)
            return com.barath.common.dto.MealWastageEntry(type, qty)
        }
        val bf = clean(request.breakfast)
        val ln = clean(request.lunch)
        val dn = clean(request.dinner)
        val entity = messWastageRepository.findById(localDate).orElse(
            com.barath.gceshostelserver.data.entity.MessWastageEntity(localDate)
        ).apply {
            bfType = bf.type; bfQty = bf.qty
            lnType = ln.type; lnQty = ln.qty
            dnType = dn.type; dnQty = dn.qty
            updatedBy = authentication?.name
            updatedAt = java.time.OffsetDateTime.now()
        }
        messWastageRepository.save(entity)
        return ResponseEntity.ok(
            com.barath.common.dto.MessWastageDto(
                date = localDate.toString(), breakfast = bf, lunch = ln, dinner = dn
            )
        )
    }

    private fun wastageFor(date: LocalDate): com.barath.gceshostelserver.data.entity.MessWastageEntity {
        return try {
            messWastageRepository.findById(date).orElse(
                com.barath.gceshostelserver.data.entity.MessWastageEntity(date)
            )
        } catch (e: Exception) {
            com.barath.gceshostelserver.data.entity.MessWastageEntity(date)
        }
    }
}
