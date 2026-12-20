package com.barath.gceshostelserver.controller

import com.barath.common.dto.AttendanceRequest
import com.barath.common.dto.MessageResponse
import com.barath.common.dto.SQLAttendance
import com.barath.common.dto.ViewAttendanceResponse
import com.barath.common.exception.PermissionDeniedException
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.data.mapper.toDomain
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.getOrThrow
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import jakarta.validation.Valid

@RestController
@RequestMapping("/api")
open class AttendanceController(
    protected val userRepository: UserRepository,
    protected val awayService: com.barath.gceshostelserver.service.messreduction.MessReductionAwayService? = null
) {
    @PostMapping("/update_attendance")
    fun updateAttendance(
        @com.barath.gceshostelserver.security.CurrentUserId userId: String,
        @Valid @RequestBody request: AttendanceRequest
    ): ResponseEntity<MessageResponse> {
        val user = userRepository.getOrThrow(userId, "User")
        
        if (user is StudentEntity) {
            if (!user.toDomain().permission.attendanceCap.canPost) {
                throw PermissionDeniedException("Not allowed to update attendance")
            }
            // Away on an approved mess reduction: present again only from the arrival day.
            if (request.state) awayService?.requireNotLocked(user.id, "Marking present")
            user.attendance = request.state
            userRepository.save(user)
            return ResponseEntity.ok(MessageResponse("Attendance updated", success = true))
        }
        throw PermissionDeniedException("Action not allowed")
    }

    @PostMapping("/get_attendance")
    fun getAttendance(): ResponseEntity<ViewAttendanceResponse> {
        val away = awayService?.let { it.awayOn(it.today()) }.orEmpty()
        val usersOptional = userRepository.getAttendanceRaw(
            com.barath.gceshostelserver.service.messreduction.MessReductionAwayService.inList(away)
        ).map {
            SQLAttendance(
                year = (it["year"] as? Number)?.toInt() ?: 0,
                dept = it["dept"] as? String ?: "",
                gender = it["gender"] as? String ?: "",
                totalDeptWise = (it["totalDeptWise"] as? Number)?.toInt() ?: 0,
                presentCount = (it["presentCount"] as? Number)?.toInt() ?: 0
            )
        }
        val now = java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Kolkata"))
        val dateStr = now.toLocalDate().toString()
        val dayName = now.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH)

        if (usersOptional.isEmpty()) return ResponseEntity.ok(ViewAttendanceResponse(message = "No Student Data Available"))
        return ResponseEntity.ok(
            ViewAttendanceResponse(
                success = true,
                message = "Data Loaded",
                attendanceData = usersOptional,
                date = dateStr,
                dayOfWeek = dayName
            )
        )
    }


}