package com.barath.gceshostelserver.controller

import com.barath.common.dto.AttendanceRequest
import com.barath.common.dto.MessageResponse
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.data.mapper.toDomain
import com.barath.gceshostelserver.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api")
open class AttendanceController(private val userRepository: UserRepository) {
    @PostMapping("/update_attendance")
    fun updateAttendance(@RequestBody request: AttendanceRequest): ResponseEntity<MessageResponse> {
        val userOptional = userRepository.findById(request.id)
        if (userOptional.isEmpty) return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(MessageResponse(message = "User not found", success = false))

        val user = userOptional.get()
        if (user is StudentEntity) {
            if (user.toDomain().permission.attendanceCap.canPost) {
                user.attendance = request.state
                userRepository.save(user)
                return ResponseEntity.ok(MessageResponse("Attendance updated", success = true))
            }
        }
        return ResponseEntity.badRequest().body(MessageResponse("Action not Allowed", success = false))
    }
}