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
    /**
     * Get students with optional filtering.
     * Use filters to view students from other classes if HEAD.
     */
    @Transactional(readOnly = true)
    fun getStudentsForHead(headId: String, filterDept: String? = null, filterYear: Int? = null): ManagedStudentsResponse {
        val head = userRepository.getStudentOrThrow(headId)
        
        // Verify HEAD has appropriate admin level
        if (head.admin_level != "HEAD_DEPT" && head.admin_level != "HEAD_HOSTEL" && head.admin_level != "MR" && head.admin_level != "HEAD") {
            throw PermissionDeniedException("Only HEAD_DEPT or higher can manage users")
        }

        // Determine effective filters
        // If regular HEAD_DEPT, force own class (unless they are HEAD_HOSTEL/MR/HEAD if we decide to give them god mode too)
        // Requirement says: "HEAD also remove any individual he can view dept wise,year wise just raw full control"
        // So we allow HEAD to view any if filters are provided. If no filters, default to own class? 
        // Or if no filters and HEAD, show own class.
        
        val targetDept = if (head.admin_level == "HEAD" && filterDept != null) filterDept else head.dept
        val targetYear = if (head.admin_level == "HEAD" && filterYear != null) filterYear else head.year
        val targetGender = head.gender // Usually gender is fixed per hostel block, so probably keep this restricted or allow if needed. Keeping restricted for now unless asked.

        // Find students
        val students = userRepository.findAllStudents()
            .filter { student ->
                student.year == targetYear &&
                (targetDept == "ALL" || student.dept == targetDept) && // Allow "ALL" dept view if needed
                student.gender == targetGender &&
                student.admin_level == "NONE" 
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

        val classInfo = if(head.admin_level == "HEAD" && (filterDept != null || filterYear != null)) {
            "viewing: $targetDept - Year $targetYear"
        } else {
            "${head.dept} - Year ${head.year} - ${head.gender}"
        }
        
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
        if (head.admin_level != "HEAD_DEPT" && head.admin_level != "HEAD_HOSTEL" && head.admin_level != "MR" && head.admin_level != "HEAD") {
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
            isProfileComplete = false  
        )

        userRepository.save(skeletonStudent)
        
        return "Student $regno added successfully. Default password: $regno"
    }

    /**
     * Bulk add students in a range (e.g. 23cs501 to 23cs560)
     */
    @Transactional
    fun addBundleStudents(
        headId: String, 
        startRegNo: String, 
        endRegNo: String, 
        dept: String, 
        year: Int, 
        gender: String
    ): String {
        val head = userRepository.getStudentOrThrow(headId)
        
        if (head.admin_level != "HEAD") {
             throw PermissionDeniedException("Only HEAD can use bulk add")
        }
        
        // Extract prefix and number
        // Assuming format like "23cs501" -> prefix "23cs", number 501
        // Simple regex to split alpha and numeric
        val regex = Regex("([a-zA-Z0-9]*?)([0-9]+)$")
        val startMatch = regex.find(startRegNo) ?: throw ValidationException("Invalid start RegNo format")
        val endMatch = regex.find(endRegNo) ?: throw ValidationException("Invalid end RegNo format")
        
        val startPrefix = startMatch.groupValues[1]
        val startNum = startMatch.groupValues[2].toLong()
        
        val endPrefix = endMatch.groupValues[1]
        val endNum = endMatch.groupValues[2].toLong()
        
        if (startPrefix != endPrefix) {
            throw ValidationException("Prefixes must match (e.g., 23cs...)")
        }
        
        if (startNum > endNum) {
             throw ValidationException("Start RegNo number must be less than End RegNo")
        }
        
        var addedCount = 0
        var skippedCount = 0
        val createdIds = mutableListOf<String>()
        
        for (num in startNum..endNum) {
            val currentRegNo = "$startPrefix$num"
            if (!userRepository.existsById(currentRegNo)) {
                val student = StudentEntity(
                    id = currentRegNo,
                    name = "Student $currentRegNo",
                    password = passwordEncoder.encode(currentRegNo),
                    dept = dept,
                    year = year,
                    gender = gender,
                    admin_level = "NONE",
                    isProfileComplete = false
                )
                userRepository.save(student)
                addedCount++
                createdIds.add(currentRegNo)
            } else {
                skippedCount++
            }
        }
        
        return "Added $addedCount students (${startPrefix}$startNum - ${startPrefix}$endNum). Skipped $skippedCount existing."
    }

    /**
     * Remove a student (with security check) and send forced logout notification
     */
    @Transactional
    fun removeStudent(headId: String, regno: String): String {
        val head = userRepository.getStudentOrThrow(headId)
        
        // Verify HEAD has appropriate admin level
        if (head.admin_level != "HEAD_DEPT" && head.admin_level != "HEAD_HOSTEL" && head.admin_level != "MR" && head.admin_level != "HEAD") {
            throw PermissionDeniedException("Only HEAD admin levels can remove users")
        }

        // Get the target student
        val student = userRepository.findById(regno).orElseThrow {
            ResourceNotFoundException("Student", regno)
        }

        if (student !is StudentEntity) {
            throw NotAStudentException(regno)
        }

        // Security check: 
        // If HEAD -> Full Control (can remove anyone)
        // If HEAD_DEPT -> Class Restriction (must match year/dept/gender)
        if (head.admin_level != "HEAD" && head.admin_level != "MR") {
             if (student.year != head.year || 
                student.dept != head.dept || 
                student.gender != head.gender) {
                throw PermissionDeniedException("Cannot remove student from another class")
            }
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

    /**
     * Promote students to next academic year
     * Security: Only HEAD can use this
     */
    @Transactional
    fun promoteStudentsYear(headId: String, fromYear: Int, toYear: Int, dept: String? = null): String {
        val head = userRepository.getStudentOrThrow(headId)
        
        // SECURITY: Only HEAD can promote years
        if (head.admin_level != "HEAD") {
            throw PermissionDeniedException("Only HEAD can promote students to next year")
        }
        
        // Validation
        if (fromYear < 1 || fromYear > 4 || toYear < 1 || toYear > 4) {
            throw ValidationException("Year must be between 1 and 4")
        }
        
        if (toYear <= fromYear) {
            throw ValidationException("Target year must be greater than current year")
        }
        
        // Find students to promote
        val studentsToPromote = userRepository.findAllStudents()
            .filter { student ->
                student.year == fromYear &&
                student.gender == head.gender &&  // Same gender hostel block
                (dept == null || student.dept == dept) &&  // Dept filter if provided
                student.admin_level == "NONE"  // Only promote regular students
            }
        
        if (studentsToPromote.isEmpty()) {
            return "No students found matching criteria (Year $fromYear${dept?.let { ", $it" } ?: ""})"
        }
        
        // Promote students
        var promotedCount = 0
        studentsToPromote.forEach { student ->
            student.year = toYear
            userRepository.save(student)
            promotedCount++
        }
        
        return "Promoted $promotedCount students from Year $fromYear to Year $toYear${dept?.let { " ($it)" } ?: ""}"
    }

    /**
     * Bulk delete students by filters or selected list
     * Security: Only HEAD can use this
     */
    @Transactional
    fun bulkDeleteStudents(headId: String, year: Int? = null, dept: String? = null, regnos: List<String>? = null): String {
        val head = userRepository.getStudentOrThrow(headId)
        
        // SECURITY: Only HEAD can bulk delete
        if (head.admin_level != "HEAD") {
            throw PermissionDeniedException("Only HEAD can perform bulk delete operations")
        }
        
        // Validation: Must provide either filters OR specific regnos
        if (year == null && dept == null && regnos.isNullOrEmpty()) {
            throw ValidationException("Must provide either year/dept filters or specific student IDs")
        }
        
        val studentsToDelete = if (!regnos.isNullOrEmpty()) {
            // Delete specific students by regnos
            regnos.mapNotNull { regno ->
                val user = userRepository.findById(regno).orElse(null)
                if (user is StudentEntity && user.admin_level == "NONE") user else null
            }
        } else {
            // Delete by filters
            userRepository.findAllStudents()
                .filter { student ->
                    (year == null || student.year == year) &&
                    (dept == null || student.dept == dept) &&
                    student.gender == head.gender &&  // Restrict to same hostel block
                    student.admin_level == "NONE"  // Never delete admin users
                }
        }
        
        if (studentsToDelete.isEmpty()) {
            return "No students found matching deletion criteria"
        }
        
        // Send logout notifications
        studentsToDelete.forEach { student ->
            try {
                if (student.fcmToken != null) {
                    fcmService.sendDataNotification(
                        targetUserId = student.id,
                        data = mapOf(
                            "action" to "FORCE_LOGOUT",
                            "reason" to "Account deleted by admin"
                        )
                    )
                }
            } catch (e: Exception) {
                // Log but don't fail deletion
                println("Failed to send logout notification to ${student.id}: ${e.message}")
            }
        }
        
        // Delete students
        userRepository.deleteAll(studentsToDelete)
        
        val filterDesc = buildString {
            if (year != null) append("Year $year")
            if (dept != null) {
                if (isNotEmpty()) append(", ")
                append("Dept $dept")
            }
            if (regnos != null) append("${regnos.size} selected students")
        }
        
        return "Deleted ${studentsToDelete.size} students ($filterDesc)"
    }
}

