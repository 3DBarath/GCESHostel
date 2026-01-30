package com.barath.gceshostelserver.controller

import com.barath.common.dto.DailyStatusRequest
import com.barath.common.dto.DailyStatusResponse
import com.barath.common.dto.WeeklyDietPlanRequest
import com.barath.gceshostelserver.data.entity.StudentDailyStatusEntity
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.data.entity.WeeklyDietPlanEntity
import com.barath.gceshostelserver.repository.StudentDailyStatusRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.WeeklyDietPlanRepository
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/smart")
class SmartFoodController(
    private val weeklyDietPlanRepository: WeeklyDietPlanRepository,
    private val studentDailyStatusRepository: StudentDailyStatusRepository,
    private val userRepository: UserRepository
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
            mon_bf = request.mon_bf; mon_ln = request.mon_ln; mon_dn = request.mon_dn
            tue_bf = request.tue_bf; tue_ln = request.tue_ln; tue_dn = request.tue_dn
            wed_bf = request.wed_bf; wed_ln = request.wed_ln; wed_dn = request.wed_dn
            thu_bf = request.thu_bf; thu_ln = request.thu_ln; thu_dn = request.thu_dn
            fri_bf = request.fri_bf; fri_ln = request.fri_ln; fri_dn = request.fri_dn
            sat_bf = request.sat_bf; sat_ln = request.sat_ln; sat_dn = request.sat_dn
            sun_bf = request.sun_bf; sun_ln = request.sun_ln; sun_dn = request.sun_dn
        }

        weeklyDietPlanRepository.save(plan)
        return ResponseEntity.ok("Weekly plan updated")
    }

    @GetMapping("/next-day/{userId}")
    fun getNextDayStatus(@PathVariable userId: String): ResponseEntity<DailyStatusResponse> {
        val userOpt = userRepository.findById(userId)
        if (userOpt.isEmpty) return ResponseEntity.status(404).build()
        
        val student = userOpt.get() as? StudentEntity ?: return ResponseEntity.status(403).build()

        val status = studentDailyStatusRepository.findById(student.id).orElse(
            StudentDailyStatusEntity(student.id, student)
        )

        return ResponseEntity.ok(
            DailyStatusResponse(
                next_day_bf = status.next_day_bf,
                next_day_ln = status.next_day_ln,
                next_day_dn = status.next_day_dn
            )
        )
    }

    @PostMapping("/next-day")
    fun updateNextDayStatus(
        @RequestBody request: DailyStatusRequest
    ): ResponseEntity<DailyStatusResponse> {
        val userOpt = userRepository.findById(request.userId)
        if (userOpt.isEmpty) return ResponseEntity.status(404).build()

        val student = userOpt.get() as? StudentEntity ?: return ResponseEntity.status(403).build()

        val status = studentDailyStatusRepository.findById(student.id).orElse(
            StudentDailyStatusEntity(student.id, student)
        ).apply {
            next_day_bf = request.next_day_bf
            next_day_ln = request.next_day_ln
            next_day_dn = request.next_day_dn
        }

        studentDailyStatusRepository.save(status)

        return ResponseEntity.ok(
            DailyStatusResponse(
                next_day_bf = status.next_day_bf,
                next_day_ln = status.next_day_ln,
                next_day_dn = status.next_day_dn
            )
        )
    }
}
