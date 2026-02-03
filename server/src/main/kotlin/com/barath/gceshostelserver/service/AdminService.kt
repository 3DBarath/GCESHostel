package com.barath.gceshostelserver.service

import com.barath.common.dto.ManagedStudentDTO
import com.barath.common.dto.ManagedStudentsResponse
import com.barath.common.exception.NotAStudentException
import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ResourceNotFoundException
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.getOrThrow
import com.barath.gceshostelserver.repository.getStudentOrThrow
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class AdminService(
    private val userRepository: UserRepository,
    private val passwordEncoder: PasswordEncoder,
    private val fcmService: FCMService
) {

    /**
     * Get all students managed by a HEAD (same year, dept, gender)
     */
    fun getStudentsForHead(headId: String): ManagedStudentsResponse {
        val head = userRepository.getStudentOrThrow(headId)
        
        // Verify HEAD has appropriate admin level
        if (head.admin_level != "HEAD_DEPT" && head.admin_level != "HEAD_HOSTEL" && head.admin_level != "MR") {
            throw PermissionDeniedException("Only HEAD_DEPT or higher can manage users")
        }

        // Find all students in the same class
        val students = userRepository.findAllStudents()
            .filter { student ->
                student.year == head.year &&
                student.dept == head.dept &&
                student.gender == head.gender &&
                student.admin_level == "NONE"  // Only regular students, not other heads
            }
            .map { student ->
                ManagedStudentDTO(
                    id = student.id,
                    name = student.name,
                    isProfileComplete = student.isProfileComplete,
                    year = student.year,
                    dept = student.dept,
                    gender = student.gender
                )
            }
            .sortedBy { it.id }

        val classInfo = "${head.dept} - Year ${head.year} - ${head.gender}"
        
        return ManagedStudentsResponse(
            students = students,
            classInfo = classInfo
        )
    }

    /**
     * Add a skeleton student with inherited profile from HEAD
     */
    @Transactional
    fun addSkeletonStudent(headId: String, regno: String): String {
        val head = userRepository.getStudentOrThrow(headId)
        
        // Verify HEAD has appropriate admin level
        if (head.admin_level != "HEAD_DEPT" && head.admin_level != "HEAD_HOSTEL" && head.admin_level != "MR") {
            throw PermissionDeniedException("Only HEAD_DEPT or higher can add users")
        }

        // Validate regno format
        if (regno.isBlank()) {
            throw ValidationException("Registration number cannot be empty")
        }

        // Check if user already exists
        if (userRepository.existsById(regno)) {
            throw ValidationException("User with RegNo $regno already exists")
        }

        // Create skeleton student with inherited attributes
        val skeletonStudent = StudentEntity(
            id = regno,
            name = "Student $regno",  // Placeholder name
            password = passwordEncoder.encode(regno),  // Default password = regno
            dept = head.dept,
            year = head.year,
            gender = head.gender,
            admin_level = "NONE",
            isProfileComplete = false  // Will trigger name dialog on first login
        )

        userRepository.save(skeletonStudent)
        
        return "Student $regno added successfully. Default password: $regno"
    }

    /**
     * Remove a student (with security check) and send forced logout notification
     */
    @Transactional
    fun removeStudent(headId: String, regno: String): String {
        val head = userRepository.getStudentOrThrow(headId)
        
        // Verify HEAD has appropriate admin level
        if (head.admin_level != "HEAD_DEPT" && head.admin_level != "HEAD_HOSTEL" && head.admin_level != "MR") {
            throw PermissionDeniedException("Only HEAD_DEPT or higher can remove users")
        }

        // Get the target student
        val student = userRepository.findById(regno).orElseThrow {
            ResourceNotFoundException("Student", regno)
        }

        if (student !is StudentEntity) {
            throw NotAStudentException(regno)
        }

        // Security check: Verify student belongs to HEAD's class
        if (student.year != head.year || 
            student.dept != head.dept || 
            student.gender != head.gender) {
            throw PermissionDeniedException("Cannot remove student from another class")
        }

        // Additional check: Don't allow removing other HEADs
        if (student.admin_level != "NONE") {
            throw PermissionDeniedException("Cannot remove users with admin privileges")
        }

        // Send forced logout notification BEFORE deletion
        try {
            if (student.fcmToken != null) {
                fcmService.sendNotification(
                    targetUserId = student.id,
                    title = "Account Removed",
                    body = "Your account has been removed by your class representative."
                )
                
                // Send special logout trigger with data payload
                fcmService.sendDataNotification(
                    targetUserId = student.id,
                    data = mapOf(
                        "action" to "FORCE_LOGOUT",
                        "reason" to "Account deleted by admin"
                    )
                )
            }
        } catch (e: Exception) {
            // Log but don't fail deletion if notification fails
            println("Failed to send logout notification to $regno: ${e.message}")
        }

        userRepository.delete(student)
        
        return "Student $regno removed successfully"
    }

    /**
     * Complete user profile (first login name entry)
     */
    @Transactional
    fun completeUserProfile(userId: String, fullName: String): String {
        val user = userRepository.getOrThrow(userId, "User")

        // Validate name
        if (fullName.isBlank()) {
            throw ValidationException("Name cannot be empty")
        }

        // Update profile
        user.name = fullName.trim()
        user.isProfileComplete = true
        
        userRepository.save(user)
        
        return "Profile completed successfully"
    }
}

