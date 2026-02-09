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
    private val fcmService: FCMService,
    private val studentRepository: com.barath.gceshostelserver.repository.StudentRepository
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

        // NEW: Check if target year is empty before promoting
        // This validation must happen AFTER resolving targetDept, so moved slight down logic to resolve dept first
        
        if (head.admin_level == "HEAD") {
            targetDept = dept ?: head.dept 
        } else if (head.admin_level == "HEAD_DEPT") {
            // Strict Scope
            if (dept != null && dept != head.dept) {
                throw PermissionDeniedException("Cannot promote students from another department")
            }
            if (fromYear != head.year) {
                 throw PermissionDeniedException("Cannot promote students from other years")
            }
            targetDept = head.dept
        } else {
             throw PermissionDeniedException("Insufficient permissions to promote students")
        }

        // Validate Validation: Prevent promoting if target year is not empty
        val targetYearCount = if (head.admin_level == "HEAD" && dept == null) {
            studentRepository.countStudentsInYearGlobal(toYear, targetGender)
        } else {
            studentRepository.countStudentsInYear(toYear, targetDept, targetGender)
        }

        if (targetYearCount > 0) {
            val scopeDesc = if (head.admin_level == "HEAD" && dept == null) "All Departments" else targetDept
            throw ValidationException(
                "Cannot promote Year $fromYear to Year $toYear. Year $toYear already contains $targetYearCount students ($scopeDesc - $targetGender). " +
                "Please delete or promote existing Year $toYear students first."
            )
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
                // HEAD: Global search (within gender block), can see Admins
                // HEAD_DEPT: Strict Class search, can see Admins in their class
                val isScopeMatch = (targetDept == null || student.dept == targetDept) &&
                                   (targetYear == null || student.year == targetYear) &&
                                   student.gender == targetGender
                
                // Allow searching for any admin level (removed check for "NONE")
                
                isScopeMatch && (student.name.contains(query, ignoreCase = true) || student.id.contains(query, ignoreCase = true))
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

    /**
     * Get student counts grouped by year
     */
    @Transactional(readOnly = true)
    fun getStudentCounts(headId: String, dept: String? = null): com.barath.common.dto.StudentCountResponse {
        val head = userRepository.getStudentOrThrow(headId)
        
        if (head.admin_level !in listOf("HEAD", "HEAD_DEPT")) {
            throw PermissionDeniedException("Insufficient permissions")
        }
        
        val targetDept: String?
        val targetGender: String = head.gender
        
        if (head.admin_level == "HEAD") {
            targetDept = dept  // null = all departments
        } else {
            // HEAD_DEPT restricted to own dept
            if (dept != null && dept != head.dept) {
                throw PermissionDeniedException("Cannot view counts for another department")
            }
            targetDept = head.dept
        }
        
        val results = if (targetDept != null) {
            studentRepository.countByYearDeptGender(targetDept, targetGender)
        } else {
            studentRepository.countByYearGender(targetGender)
        }
        
        val counts = results.map { row ->
            com.barath.common.dto.YearCountDTO(
                year = row[0] as Int,
                count = (row[1] as Long).toInt()
            )
        }
        
        val totalCount = counts.sumOf { it.count }
        val scope = if (targetDept != null) "$targetDept - $targetGender" else "All Departments - $targetGender"
        
        return com.barath.common.dto.StudentCountResponse(
            counts = counts,
            totalCount = totalCount,
            scope = scope
        )
    }

    /**
     * Delete final year (year 4) students
     */
    @Transactional
    fun deleteFinalYearStudents(headId: String, dept: String? = null, confirmation: String): String {
        val head = userRepository.getStudentOrThrow(headId)
        
        if (head.admin_level != "HEAD") {
            throw PermissionDeniedException("Only HEAD can delete final year students")
        }

        if (confirmation != "DELETE YEAR 4") {
            throw ValidationException("Incorrect confirmation text. Please type 'DELETE YEAR 4'")
        }
        
        val targetGender = head.gender
        
        // Find year 4 students (ALL accounts, including admins)
        val studentsToDelete = userRepository.findAllStudents()
            .filter { student ->
                student.year == 4 &&
                student.gender == targetGender &&
                (dept == null || student.dept == dept)
            }
        
        if (studentsToDelete.isEmpty()) {
            return "No final year students found for deletion"
        }
        
        // Send notifications
        studentsToDelete.forEach { student ->
            try {
                if (student.fcmToken != null) {
                    fcmService.sendDataNotification(
                        targetUserId = student.id,
                        data = mapOf(
                            "action" to "FORCE_LOGOUT",
                            "reason" to "Graduated - Account removed by admin"
                        )
                    )
                }
            } catch (e: Exception) {
                println("Failed to send logout notification: ${e.message}")
            }
        }
        
        userRepository.deleteAll(studentsToDelete)
        
        val deptDesc = dept ?: "All Departments"
        return "Deleted ${studentsToDelete.size} final year students ($deptDesc)"
    }

    /**
     * Cascade Promotion: Delete Year 4 -> Promote 3to4 -> 2to3 -> 1to2
     */
    @Transactional
    fun cascadePromotion(headId: String, dept: String? = null, confirmation: String): String {
        val head = userRepository.getStudentOrThrow(headId)
        
        if (head.admin_level != "HEAD") {
            throw PermissionDeniedException("Only HEAD can perform cascade promotion")
        }
        
        if (confirmation != "DELETE YEAR 4") {
            throw ValidationException("Incorrect confirmation text. Please type 'DELETE YEAR 4'")
        }

        val targetGender = head.gender

        // 1. Delete Year 4 (ALL accounts, including admins)
        val year4Students = userRepository.findAllStudents().filter { 
            it.year == 4 && it.gender == targetGender && (dept == null || it.dept == dept)
        }
        
        // Send logout notifications for Y4
        year4Students.forEach { student ->
            try {
                if (student.fcmToken != null) {
                    fcmService.sendDataNotification(
                        targetUserId = student.id,
                        data = mapOf(
                            "action" to "FORCE_LOGOUT",
                            "reason" to "Graduated - Account removed by admin"
                        )
                    )
                }
            } catch (e: Exception) {
                println("Failed to send logout notification: ${e.message}")
            }
        }

        userRepository.deleteAll(year4Students)
        val deletedCount = year4Students.size
        
        // 2. Promote 3 -> 4
        // Logic: Filter, update object, saveAll.
        // NOTE: We must fetch fresh lists or handle careful filtering if we fetched all at once.
        // Fetching all students once and processing in memory might be safer for transaction consistency?
        // Let's query by year to be simple.
        
        // Note: We need to handle them in order 3->4, 2->3, 1->2 so we don't double promote if we iterate wildly.
        // But since we query specific years, it's fine.
        
        val year3 = userRepository.findAllStudents().filter { 
            it.year == 3 && it.gender == targetGender && (dept == null || it.dept == dept) && it.admin_level == "NONE" 
        }
        year3.forEach { it.year = 4 }
        userRepository.saveAll(year3)
        
        val year2 = userRepository.findAllStudents().filter { 
            it.year == 2 && it.gender == targetGender && (dept == null || it.dept == dept) && it.admin_level == "NONE" 
        }
        year2.forEach { it.year = 3 }
        userRepository.saveAll(year2)

        val year1 = userRepository.findAllStudents().filter { 
            it.year == 1 && it.gender == targetGender && (dept == null || it.dept == dept) && it.admin_level == "NONE" 
        }
        year1.forEach { it.year = 2 }
        userRepository.saveAll(year1)
        
        val deptDesc = dept ?: "All Departments"
        return "Cascade Complete ($deptDesc): Deleted $deletedCount Year 4s. Promoted: Y3->Y4 (${year3.size}), Y2->Y3 (${year2.size}), Y1->Y2 (${year1.size})"
    }

    /**
     * Transfer admin access from current HEAD to target user
     */
    @Transactional
    fun transferAdminAccess(currentHeadId: String, targetUserId: String, confirmation: String): String {
        // 1. Validate current user is HEAD
        val currentHead = userRepository.getStudentOrThrow(currentHeadId)
        
        if (currentHead.admin_level != "HEAD") {
            throw PermissionDeniedException("Only HEAD can transfer admin access")
        }

        // 2. Validate confirmation string
        if (confirmation != "TRANSFER ADMIN ACCESS") {
            throw ValidationException("Incorrect confirmation text. Please type 'TRANSFER ADMIN ACCESS'")
        }

        // 3. Validate self-transfer
        if (currentHeadId == targetUserId) {
            throw ValidationException("Cannot transfer admin access to yourself")
        }

        // 4. Validate target user exists and is in same gender group
        val targetUser = studentRepository.findById(targetUserId).orElse(null)
            ?: throw ValidationException("Target user not found")
        
        if (targetUser.gender != currentHead.gender) {
            throw ValidationException("Target user is not in the same gender group (${currentHead.gender})")
        }

        // 5. Validate target is not already HEAD
        if (targetUser.admin_level == "HEAD") {
            throw ValidationException("Target user is already a HEAD. Cannot transfer to existing HEAD.")
        }

        // 6. Perform the transfer
        currentHead.admin_level = "NONE"
        targetUser.admin_level = "HEAD"
        
        studentRepository.save(currentHead)
        studentRepository.save(targetUser)

        // 7. Send logout notifications to both users
        listOf<StudentEntity>(currentHead, targetUser).forEach { user ->
            try {
                if (user.fcmToken != null) {
                    val reason = if (user.id == currentHeadId) {
                        "Admin access transferred to ${targetUser.name ?: targetUser.id}"
                    } else {
                        "You have been promoted to HEAD by ${currentHead.name ?: currentHead.id}"
                    }
                    
                    fcmService.sendDataNotification(
                        targetUserId = user.id,
                        data = mapOf(
                            "action" to "FORCE_LOGOUT",
                            "reason" to reason
                        )
                    )
                }
            } catch (e: Exception) {
                println("Failed to send logout notification to ${user.id}: ${e.message}")
            }
        }

        return "Admin access transferred successfully from ${currentHead.name ?: currentHeadId} to ${targetUser.name ?: targetUserId}. Both users have been logged out."
    }
}


