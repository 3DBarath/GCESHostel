package com.barath.gceshostelserver.controller

import com.barath.common.dto.*
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.data.mapper.toDomain
import com.barath.gceshostelserver.repository.UserRepository
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api")
open class AttendanceController(protected val userRepository: UserRepository) {
    @PostMapping("/update_attendance")
    fun updateAttendance(@RequestBody request: AttendanceRequest): ResponseEntity<MessageResponse> {
        val userOptional = userRepository.findById(request.id)
        if (userOptional.isEmpty) return ResponseEntity.ok(MessageResponse(message = "User not found"))

        val user = userOptional.get()
        if (user is StudentEntity) {
            if (user.toDomain().permission.attendanceCap.canPost) {
                user.attendance = request.state
                userRepository.save(user)
                return ResponseEntity.ok(MessageResponse("Attendance updated", success = true))
            }
        }
        return ResponseEntity.ok(MessageResponse("Action not Allowed"))
    }

    @PostMapping("/get_attendance")
    fun getAttendance(): ResponseEntity<ViewAttendanceResponse> {
        val usersOptional = userRepository.getAttendanceRaw().map {
            SQLAttendance(
                year = (it[0] as Number).toInt(),
                dept = it[1] as String,
                totalDeptWise = (it[2] as Number).toInt()
            )
        }
        if (usersOptional.isEmpty()) return ResponseEntity.ok(ViewAttendanceResponse(message = "No Student Data Available"))
        return ResponseEntity.ok(
            ViewAttendanceResponse(
                success = true,
                message = "Data Loaded",
                attendanceData = usersOptional
            )
        )
    }

    @PostMapping("/get_attendance2")
    fun getAttendance2(): ResponseEntity<GetAttendanceResponse> {
        val usersOptional = userRepository.findAllStudents()
        if (usersOptional.isEmpty()) return ResponseEntity.ok(GetAttendanceResponse(message = "No Student Data Available"))
        val attendanceList = usersOptional
            .map { studentEntity ->
                val student = studentEntity.toDomain()
                AttendanceStudent(
                    id = student.id,
                    gender = student.gender,
                    dept = student.dept,
                    year = student.year,
                    attendance = student.attendance
                )
            }
        return ResponseEntity.ok(GetAttendanceResponse("Data Loaded", attendanceList = attendanceList))
    }
}