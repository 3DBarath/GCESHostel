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
    fun getStudentsForHead(headId: String, scope: String? = "global", filterDept: String? = null, filterYear: Int? = null): ManagedStudentsResponse {
        val head = userRepository.getStudentOrThrow(headId)
        
        // Verify Admin Level
        if (head.admin_level !in listOf("HEAD", "HEAD_DEPT")) {
            throw PermissionDeniedException("Insufficient permissions to view managed students")
        }

        // Scope Logic
        // HEAD: Can toggle between GLOBAL (default?) and CLASS.
        // HEAD_DEPT: Forced to CLASS.
        
        val targetDept: String?
        val targetYear: Int?
        val targetGender: String = head.gender // Always restricted to block

        if (head.admin_level == "HEAD" && scope != "class") {
            // GLOBAL VIEW
            targetDept = filterDept 
            targetYear = filterYear 
        } else {
            // CLASS VIEW (Forced for HEAD_DEPT, or explicit for HEAD)
            targetDept = head.dept
            targetYear = head.year
        }

        val students = userRepository.findManagedStudents(
            dept = targetDept,
            year = targetYear,
            gender = targetGender ?: head.gender // Fallback
        ).map { student ->
                ManagedStudentDTO(
                    id = student.id,
                    name = student.name,
                    isProfileComplete = student.isProfileComplete,
                    year = student.year,
                    dept = student.dept,
                    gender = student.gender,
                    adminLevel = student.admin_level
                )
            }

        val classInfo = when {
            head.admin_level == "HEAD" && scope != "class" -> {
                val d = targetDept ?: "All Depts"
                val y = targetYear?.let { "Year $it" } ?: "All Years"
                "Global View: $d - $y"
            }
            else -> "${head.dept} - Year ${head.year} - ${head.gender}"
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
        if (head.admin_level != "HEAD_DEPT" && head.admin_level != "HEAD") {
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
        if (head.admin_level != "HEAD_DEPT" && head.admin_level != "HEAD") {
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
        if (head.admin_level != "HEAD") {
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
        
        // Validation
        if (fromYear < 1 || fromYear > 4 || toYear < 1 || toYear > 4) {
            throw ValidationException("Year must be between 1 and 4")
        }
        
        if (toYear <= fromYear) {
            throw ValidationException("Target year must be greater than current year")
        }

        // Permission & Scoping
        val targetDept: String
        val targetGender: String = head.gender // Always restricted to block
        
        if (head.admin_level == "HEAD") {
            targetDept = dept ?: head.dept // If default needed, or allow null for all depts?
            // If HEAD passes dept, usage it. If null, maybe promote ALL depts? Dangerous.
            // Let's require dept for now to be safe, or if null, it promotes ALL depts matches year?
            // "Promote Class" usually implies one class.
            // If dept is null, we might promote entire batch. HEAD power.
        } else if (head.admin_level == "HEAD_DEPT") {
            // Strict Scope
            if (dept != null && dept != head.dept) {
                throw PermissionDeniedException("Cannot promote students from another department")
            }
            if (fromYear != head.year) {
                 // Actually, a 3rd year HEAD_DEPT might promote 2nd years? 
                 // Or they only manage "their" class (current logic: managed students are same year).
                 // "HEAD_DEPT ... Scope: Same Dept AND Same Year".
                 // So they can only promote THEIR OWN year? 
                 // If I am Year 3 Rep, I promote Year 3 to Year 4? Yes.
                 throw PermissionDeniedException("Cannot promote students from other years")
            }
            targetDept = head.dept
        } else {
             throw PermissionDeniedException("Insufficient permissions to promote students")
        }
        
        // Find students to promote
        // Logic: Promote NONE admins. 
        val studentsToPromote = userRepository.findAllStudents()
            .filter { student ->
                student.year == fromYear &&
                student.gender == targetGender && 
                (head.admin_level == "HEAD" && dept == null || student.dept == targetDept) && // Valid logic?
                // If HEAD and dept=null: promote all depts.
                // If HEAD_DEPT: targetDept is set.
                student.admin_level == "NONE"
            }
        
        if (studentsToPromote.isEmpty()) {
            return "No students found matching criteria (Year $fromYear${if(targetDept != null) ", $targetDept" else ""})"
        }
        
        // Promote students
        var promotedCount = 0
        studentsToPromote.forEach { student ->
            student.year = toYear
            userRepository.save(student)
            promotedCount++
        }
        
        val scopeMsg = if (head.admin_level == "HEAD" && dept == null) "All Departments" else targetDept
        return "Promoted $promotedCount students from Year $fromYear to Year $toYear ($scopeMsg)"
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

    /**
     * Search students globally (HEAD) or within scope (HEAD_DEPT)
     */
    @Transactional(readOnly = true)
    fun searchStudents(headId: String, query: String): ManagedStudentsResponse {
        val head = userRepository.getStudentOrThrow(headId)
        
        if (head.admin_level !in listOf("HEAD", "HEAD_DEPT")) {
             throw PermissionDeniedException("Insufficient permissions to search students")
        }
        
        // Scope logic
        val targetDept: String? = if (head.admin_level == "HEAD") null else head.dept
        val targetYear: Int? = if (head.admin_level == "HEAD") null else head.year
        val targetGender: String = head.gender // Always restricted to block
        
        val allMatches = userRepository.findAllStudents() // Optimization: Use custom query in repo if possible
            .filter { student ->
                (targetDept == null || student.dept == targetDept) &&
                (targetYear == null || student.year == targetYear) &&
                student.gender == targetGender &&
                student.admin_level == "NONE" &&
                (student.name.contains(query, ignoreCase = true) || student.id.contains(query, ignoreCase = true))
            }
            
        val dtos = allMatches.map { student ->
            ManagedStudentDTO(
                id = student.id,
                name = student.name,
                isProfileComplete = student.isProfileComplete,
                year = student.year,
                dept = student.dept,
                gender = student.gender,
                adminLevel = student.admin_level
            )
        }
        
        return ManagedStudentsResponse(
            students = dtos,
            classInfo = "Search Results: '${query}' (${dtos.size})"
        )
    }

    @Transactional
    fun updateStudentDetails(headId: String, targetId: String, newYear: Int? = null, newDept: String? = null, newGender: String? = null): String {
        val head = userRepository.getStudentOrThrow(headId)
        
        val student = userRepository.getStudentOrThrow(targetId)

        if (head.admin_level == "HEAD") {
            // Allowed
        } else if (head.admin_level == "HEAD_DEPT") {
            // Strict Scope Check
            if (student.dept != head.dept || student.year != head.year || student.gender != head.gender) {
                 throw PermissionDeniedException("Cannot edit student from another class")
            }
        } else {
             throw PermissionDeniedException("Insufficient permissions to update student details")
        }
        
        // Update fields if provided
        newYear?.let { 
            if (it < 1 || it > 4) throw ValidationException("Year must be between 1 and 4")
            student.year = it 
        }
        newDept?.let { student.dept = it }
        newGender?.let { student.gender = it }
        
        userRepository.save(student)
        return "Student details updated successfully"
    }

    @Transactional
    fun updateUserRole(headId: String, targetId: String, newRole: String): String {
        val head = userRepository.getStudentOrThrow(headId)
        
        if (head.admin_level != "HEAD") {
            throw PermissionDeniedException("Only HEAD can change user roles")
        }
        
        val targetUser = userRepository.getStudentOrThrow(targetId)
        
        // Validation: Prevent modifying other HEADs or self (unless allowed, but usually risky)
        if (targetUser.admin_level == "HEAD" && targetUser.id != head.id) {
             throw PermissionDeniedException("Cannot modify other HEAD admins")
        }
        
        // Validate new role
        val validRoles = listOf("NONE", "HEAD_DEPT", "NORMAL")
        if (newRole !in validRoles) {
            throw ValidationException("Invalid role: $newRole")
        }
        
        targetUser.admin_level = newRole
        userRepository.save(targetUser)
        return "User role updated to $newRole"
    }

}

