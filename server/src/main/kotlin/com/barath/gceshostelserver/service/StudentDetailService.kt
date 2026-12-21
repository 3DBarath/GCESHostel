package com.barath.gceshostelserver.service

import com.barath.common.dto.AdminEditRequest
import com.barath.common.dto.EditField
import com.barath.common.dto.RegisterNumberMapping
import com.barath.common.dto.StudentDetailsDTO
import com.barath.common.dto.WeeklyDietPlanRequest
import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.data.entity.AdminAuditLog
import com.barath.gceshostelserver.data.entity.StudentDailyStatusEntity
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.data.entity.WeeklyDietPlanEntity
import com.barath.gceshostelserver.data.entity.json.DailyMeals
import com.barath.gceshostelserver.data.entity.json.WeeklyDietPlanJson
import com.barath.gceshostelserver.repository.AdminAuditLogRepository
import com.barath.gceshostelserver.repository.StudentDailyStatusRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.getOrThrow
import com.barath.gceshostelserver.repository.getStudentOrThrow
import com.barath.gceshostelserver.repository.WeeklyDietPlanRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class StudentDetailService(
    private val userRepository: UserRepository,
    private val dailyStatusRepository: StudentDailyStatusRepository,
    private val weeklyPlanRepository: WeeklyDietPlanRepository,
    private val auditLogRepository: AdminAuditLogRepository,
    private val passwordEncoder: org.springframework.security.crypto.password.PasswordEncoder,
    private val awayService: com.barath.gceshostelserver.service.messreduction.MessReductionAwayService? = null
) {

    @Transactional(readOnly = true)
    fun getStudentDetails(requesterId: String, studentId: String): StudentDetailsDTO {
        val requester = userRepository.getOrThrow(requesterId, "User")
        val requesterRole = requester.role ?: "NONE"
        val student = userRepository.getStudentOrThrow(studentId)

        if (requesterRole != "DEV_ADMIN" && requesterRole != "STAFF_ADMIN" && requesterRole != "STAFF_WARDEN") {
            val requesterStudent = requester as? StudentEntity
            if (requesterStudent != null) {
                if (requesterStudent.gender != student.gender) {
                    throw PermissionDeniedException("Cannot view details of a student from another gender block")
                }
                if (requesterRole == "HEAD_DEPT" &&
                    (requesterStudent.dept != student.dept || requesterStudent.year != student.year)
                ) {
                    throw PermissionDeniedException("Cannot view details of a student from another class")
                }
            }
        }

        val dailyStatus = dailyStatusRepository.findByStudent(student).orElse(null)
        val weeklyPlan = weeklyPlanRepository.findById(student.id).orElse(null)

        val weeklyFoodCount = weeklyPlan?.mealPreferences?.let { p ->
            listOf(
                p.monday, p.tuesday, p.wednesday, p.thursday, p.friday, p.saturday, p.sunday
            ).sumOf { day ->
                (if (day.breakfast) 1 else 0) + (if (day.lunch) 1 else 0) + (if (day.dinner) 1 else 0)
            }
        } ?: 0

        val now = java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Kolkata"))
        val isAfterNoon = now.hour >= 12
        val planDate = if (isAfterNoon) now.toLocalDate().plusDays(2) else now.toLocalDate().plusDays(1)
        val dayName = planDate.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH)
        val planLabel = "$dayName's Plan"

        val weeklyPlanRequest = weeklyPlan?.let { p ->
            val pref = p.mealPreferences
            WeeklyDietPlanRequest(
                userId = student.id,
                mon_bf = pref.monday.breakfast, mon_ln = pref.monday.lunch, mon_dn = pref.monday.dinner,
                tue_bf = pref.tuesday.breakfast, tue_ln = pref.tuesday.lunch, tue_dn = pref.tuesday.dinner,
                wed_bf = pref.wednesday.breakfast, wed_ln = pref.wednesday.lunch, wed_dn = pref.wednesday.dinner,
                thu_bf = pref.thursday.breakfast, thu_ln = pref.thursday.lunch, thu_dn = pref.thursday.dinner,
                fri_bf = pref.friday.breakfast, fri_ln = pref.friday.lunch, fri_dn = pref.friday.dinner,
                sat_bf = pref.saturday.breakfast, sat_ln = pref.saturday.lunch, sat_dn = pref.saturday.dinner,
                sun_bf = pref.sunday.breakfast, sun_ln = pref.sunday.lunch, sun_dn = pref.sunday.dinner
            )
        }

        return StudentDetailsDTO(
            id = student.id,
            name = student.name,
            year = student.year,
            dept = student.dept,
            gender = student.gender,
            attendance = student.attendance,
            next_day_bf = dailyStatus?.next_day_bf ?: false,
            next_day_ln = dailyStatus?.next_day_ln ?: false,
            next_day_dn = dailyStatus?.next_day_dn ?: false,
            weeklyFoodCount = weeklyFoodCount,
            hasConfirmedToday = dailyStatus?.isVerified ?: false,
            lastLoginTime = student.lastLogin?.toString(),
            adminLevel = student.admin_level,
            isEnabled = student.isEnabled,
            disabledUntil = student.disabledUntil?.toString(),
            disableReason = student.disableReason,
            planLabel = planLabel,
            planDate = planDate.toString(),
            weeklyPlan = weeklyPlanRequest,
            active_tokens = student.activeTokens.map { it.id.toString() },
            permanent_tokens = student.permanentTokens.toList(),
            registerNumber = student.displayNumber
        )
    }

    @Transactional
    fun updateStudentDetails(
        headId: String,
        targetId: String,
        newYear: Int? = null,
        newDept: String? = null,
        newGender: String? = null,
        newRegisterNumber: String? = null,
        newEmail: String? = null,
        scheme75: Boolean? = null
    ): String {
        val head = userRepository.getOrThrow(headId, "User")
        val role = head.role ?: "NONE"
        val student = userRepository.getStudentOrThrow(targetId)

        com.barath.gceshostelserver.security.AccessPolicy.requireOffice(head, "edit student details")

        newYear?.let {
            if (it < 1 || it > 4) throw ValidationException("Year must be between 1 and 4")
            student.year = it
        }
        newDept?.let { student.dept = it }
        newGender?.let { student.gender = it }
        scheme75?.let { student.scheme75 = it }
        newRegisterNumber?.let { regNo ->
            val regNoLong = StudentManagementService.admissionNumber(regNo)
            if (student.displayNumber == regNo.trim()) return@let
            // The edit form sends the student's own number back; only another student's number is a clash.
            val holder = userRepository.findByRollNumber(regNoLong)
            if (holder != null && holder.id != student.id) {
                throw ValidationException("Register number $regNo is already assigned to another student")
            }
            changeNumber(student, regNo.trim(), regNoLong)
        }

        newEmail?.let { email ->
            if (email.isNotBlank()) {
                val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
                if (!emailRegex.matches(email)) {
                    throw ValidationException("Invalid email format")
                }
                val existingUser = userRepository.findByEmail(email)
                if (existingUser.isPresent && existingUser.get().id != student.id) {
                    throw ValidationException("Email $email is already in use by another user")
                }
                student.email = email
            } else {
                student.email = null
            }
        }

        userRepository.save(student)
        return "Student details updated successfully"
    }

    // Only rotate a verified first-login default. A personal or reset password must survive an ID edit.
    private fun changeNumber(student: StudentEntity, digits: String, numeric: Long) {
        val old = student.displayNumber
        if (old == digits) return
        val hash = student.password
        if (!student.isProfileComplete && old != null && !hash.isNullOrBlank() && passwordEncoder.matches(old, hash)) {
            student.password = passwordEncoder.encode(digits)
        }
        if (!student.isProfileComplete && student.name == "Student $old") student.name = "Student $digits"
        student.rollNumber = numeric
        student.studentNumber = digits
    }

    @Transactional
    fun bulkUpdateRegisterNumbers(headId: String, mappings: List<RegisterNumberMapping>): String {
        val head = userRepository.getOrThrow(headId, "User")
        val role = head.role ?: "NONE"
        com.barath.gceshostelserver.security.AccessPolicy.requireOffice(userRepository.getOrThrow(headId, "User"), "update register numbers")

        val toUpdate = mutableListOf<StudentEntity>()
        var skippedCount = 0
        val errors = mutableListOf<String>()

        for (mapping in mappings) {
            val studentId = mapping.identifier.trim()
            val reg = mapping.registerNo.trim()
            if (studentId.isBlank() || reg.isBlank()) continue

            val regNo = reg.toLongOrNull()?.takeIf { reg.length <= 20 && it > 0 && reg.all { c -> c in '0'..'9' } }
            if (regNo == null) {
                errors.add("Invalid register number format: $reg")
                skippedCount++
                continue
            }

            val student = userRepository.findByIdentifier(studentId) as? StudentEntity
            if (student == null) {
                errors.add("Student $studentId not found")
                skippedCount++
                continue
            }

            val existing = userRepository.findByRollNumber(regNo)
            if (existing != null && existing.id != student.id) {
                errors.add("Register number $reg already in use (for student ${existing.id})")
                skippedCount++
                continue
            }

            changeNumber(student, reg, regNo)
            toUpdate.add(student)
        }

        userRepository.saveAll(toUpdate)

        val errorMsg = if (errors.isNotEmpty()) " Errors: ${errors.joinToString("; ")}" else ""
        return "Successfully updated ${toUpdate.size} students. Skipped $skippedCount.$errorMsg"
    }

    @Transactional
    fun updateStudentField(adminId: String, request: AdminEditRequest): String {
        val admin = userRepository.getOrThrow(adminId, "User")
        val student = userRepository.getStudentOrThrow(request.targetUserId)
        val adminRole = admin.role ?: "NONE"

        // Attendance and the weekly meal plan decide what a student is billed for.
        com.barath.gceshostelserver.security.AccessPolicy.requireOffice(admin, "change another student's attendance or meal plan")

        when (request.field) {
            EditField.ATTENDANCE -> {
                if (request.attendance == true) awayService?.requireNotLocked(student.id, "Marking present")
                val previousValue = student.attendance.toString()
                val newValue = request.attendance.toString()

                student.attendance = request.attendance ?: student.attendance
                userRepository.save(student)

                val logEntry = AdminAuditLog(
                    actorId = adminId,
                    targetId = student.id,
                    actionType = "ATTENDANCE_EDIT",
                    previousValue = previousValue,
                    newValue = newValue
                )
                auditLogRepository.save(logEntry)

                return "Attendance updated successfully"
            }

            EditField.WEEKLY_PLAN -> {
                val weeklyPlan = request.weeklyPlan ?: throw ValidationException("Weekly plan data required")
                val existingPlan: WeeklyDietPlanEntity? =
                    weeklyPlanRepository.findById(student.id).orElse(null)

                fun formatPlan(p: WeeklyDietPlanJson): String {
                    val days = listOf(p.monday, p.tuesday, p.wednesday, p.thursday, p.friday, p.saturday, p.sunday)
                    val bf = days.count { it.breakfast }
                    val ln = days.count { it.lunch }
                    val dn = days.count { it.dinner }
                    return "BF:$bf, LN:$ln, DN:$dn"
                }

                val previousValue = existingPlan?.mealPreferences?.let { formatPlan(it) } ?: "None"

                val plan = existingPlan ?: WeeklyDietPlanEntity(
                    id = student.id,
                    student = student
                )

                plan.mealPreferences = WeeklyDietPlanJson(
                    monday = DailyMeals(weeklyPlan.mon_bf, weeklyPlan.mon_ln, weeklyPlan.mon_dn),
                    tuesday = DailyMeals(weeklyPlan.tue_bf, weeklyPlan.tue_ln, weeklyPlan.tue_dn),
                    wednesday = DailyMeals(weeklyPlan.wed_bf, weeklyPlan.wed_ln, weeklyPlan.wed_dn),
                    thursday = DailyMeals(weeklyPlan.thu_bf, weeklyPlan.thu_ln, weeklyPlan.thu_dn),
                    friday = DailyMeals(weeklyPlan.fri_bf, weeklyPlan.fri_ln, weeklyPlan.fri_dn),
                    saturday = DailyMeals(weeklyPlan.sat_bf, weeklyPlan.sat_ln, weeklyPlan.sat_dn),
                    sunday = DailyMeals(weeklyPlan.sun_bf, weeklyPlan.sun_ln, weeklyPlan.sun_dn)
                )

                weeklyPlanRepository.save(plan)

                val newValue = formatPlan(plan.mealPreferences)

                val logEntry = AdminAuditLog(
                    actorId = adminId,
                    targetId = student.id,
                    actionType = "WEEKLY_PLAN_EDIT",
                    previousValue = previousValue,
                    newValue = newValue
                )
                auditLogRepository.save(logEntry)

                return "Weekly plan updated successfully"
            }

            EditField.NEXT_DAY_MEALS -> {
                val nextDayMeals = request.nextDayMeals ?: throw ValidationException("Next day meals data required")
                val existingStatus = dailyStatusRepository.findByStudent(student).orElse(null)
                    ?: StudentDailyStatusEntity(
                        id = student.id,
                        student = student
                    )

                val previousValue = "BF:${existingStatus.next_day_bf}, LN:${existingStatus.next_day_ln}, DN:${existingStatus.next_day_dn}"

                existingStatus.next_day_bf = nextDayMeals.next_day_bf
                existingStatus.next_day_ln = nextDayMeals.next_day_ln
                existingStatus.next_day_dn = nextDayMeals.next_day_dn

                dailyStatusRepository.save(existingStatus)

                val newValue = "BF:${existingStatus.next_day_bf}, LN:${existingStatus.next_day_ln}, DN:${existingStatus.next_day_dn}"

                val logEntry = AdminAuditLog(
                    actorId = adminId,
                    targetId = student.id,
                    actionType = "NEXT_DAY_MEALS_EDIT",
                    previousValue = previousValue,
                    newValue = newValue
                )
                auditLogRepository.save(logEntry)

                return "Tomorrow's plan updated successfully"
            }
        }
    }
}
