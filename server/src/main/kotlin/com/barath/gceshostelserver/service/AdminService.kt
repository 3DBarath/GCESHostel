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
    private val studentRepository: com.barath.gceshostelserver.repository.StudentRepository,
    private val dailyStatusRepository: com.barath.gceshostelserver.repository.StudentDailyStatusRepository,
    private val weeklyPlanRepository: com.barath.gceshostelserver.repository.WeeklyDietPlanRepository,
    private val auditLogRepository: com.barath.gceshostelserver.repository.AdminAuditLogRepository,
    private val entityManager: jakarta.persistence.EntityManager
) {

    /**
     * Get all students managed by a HEAD (same year, dept, gender)
     */
    /**
     * Get students with optional filtering.
     * Use filters to view students from other classes if HEAD.
     */
    @Transactional(readOnly = true)
    fun getStudentsForHead(
        headId: String,
        scope: String? = "global",
        filterDept: String? = null,
        filterYear: Int? = null
    ): ManagedStudentsResponse {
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
     * Add a single student with full details (for HEAD admins)
     * Avoids ID truncation by handling regno as string
     */
    @Transactional
    fun addSingleStudent(
        headId: String,
        regno: String,
        name: String,
        dept: String,
        year: Int,
        gender: String
    ): String {
        val head = userRepository.getStudentOrThrow(headId)

        // Validation: HEAD only
        if (head.admin_level != "HEAD") {
            throw PermissionDeniedException("Only HEAD can add students with full details")
        }

        // Scope Validation: Gender Must Match
        if (gender != head.gender) {
            throw ValidationException("Cannot add student to a different gender block")
        }

        // Validate regno format (basic check)
        if (regno.isBlank()) {
            throw ValidationException("Registration number cannot be empty")
        }

        // Check availability
        if (userRepository.existsById(regno)) {
            throw ValidationException("User with RegNo $regno already exists")
        }

        // Create student
        val student = StudentEntity(
            id = regno,
            name = name.ifBlank { "Student $regno" },
            password = passwordEncoder.encode(regno), // Default pwd = regno
            dept = dept,
            year = year,
            gender = gender,
            admin_level = "NONE",
            isProfileComplete = name.isNotBlank()
        )

        userRepository.save(student)

        return "Student $regno added successfully"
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

        val regex = Regex("([a-zA-Z0-9]*?)([0-9]+)$")
        val startMatch = regex.find(startRegNo) ?: throw ValidationException("Invalid start")
        val endMatch = regex.find(endRegNo) ?: throw ValidationException("Invalid end")

        val prefix = startMatch.groupValues[1]
        val startNum = startMatch.groupValues[2].toLong()
        val endNum = endMatch.groupValues[2].toLong()

        if (startNum > endNum) throw ValidationException("Invalid range")

        // 1. generate all ids
        val allIds = (startNum..endNum).map { "$prefix$it" }

        // 2. fetch existing in ONE query
        val existing = userRepository.findAllById(allIds).map { it.id }.toSet()

        val toCreate = allIds.filter { it !in existing }

        // 3. HASH IN PARALLEL (CPU phase)
        val students = toCreate.parallelStream().map { id ->
            StudentEntity(
                id = id,
                name = "Student $id",
                password = passwordEncoder.encode(id),
                dept = dept,
                year = year,
                gender = gender,
                admin_level = "NONE",
                isProfileComplete = false
            )
        }.toList()

        // 4. SINGLE BATCH INSERT
        userRepository.saveAll(students)

        return "Added ${students.size}, skipped ${existing.size}"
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
                student.gender != head.gender
            ) {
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
        // Use pessimistic locking to prevent race conditions
        // Lock all students in target year to ensure atomicity
        val lockQuery = entityManager.createQuery(
            "SELECT s FROM StudentEntity s WHERE s.year = :year AND s.dept = :dept AND s.gender = :gender",
            StudentEntity::class.java
        )
        lockQuery.setParameter("year", toYear)
        lockQuery.setParameter("dept", targetDept)
        lockQuery.setParameter("gender", targetGender)
        lockQuery.setLockMode(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
        val lockedStudents = lockQuery.resultList

        if (lockedStudents.isNotEmpty()) {
            val scopeDesc = if (head.admin_level == "HEAD" && dept == null) "All Departments" else targetDept
            throw ValidationException(
                "Cannot promote Year $fromYear to Year $toYear. Year $toYear already contains ${lockedStudents.size} students ($scopeDesc - $targetGender). " +
                        "Please delete or promote existing Year $toYear students first."
            )
        }

        // Find students to promote
        // Logic: Promote NONE admins. 
        val studentsToPromote = userRepository.findAllStudents()
            .filter { student ->
                student.year == fromYear &&
                        student.gender == targetGender &&
                        (head.admin_level == "HEAD" && dept == null || student.dept == targetDept)
                // Admins are now promoted too - they keep their admin role, just change year
            }

        if (studentsToPromote.isEmpty()) {
            return "No students found matching criteria (Year $fromYear${if (targetDept != null) ", $targetDept" else ""})"
        }

        // Promote students
        var promotedCount = 0
        val promotedStudentIds = mutableListOf<String>()
        studentsToPromote.forEach { student ->
            student.year = toYear
            userRepository.save(student)
            promotedCount++
            promotedStudentIds.add(student.id)
        }

        // Audit Log: Record bulk promotion
        val auditLog = com.barath.gceshostelserver.data.entity.AdminAuditLog(
            actorId = headId,
            targetId = "",  // Bulk operation, no single target
            actionType = "BULK_PROMOTE",
            previousValue = "Year $fromYear: ${promotedStudentIds.joinToString(",")}",
            newValue = "Year $toYear",
            ipAddress = null
        )
        auditLogRepository.save(auditLog)

        val scopeMsg = if (head.admin_level == "HEAD" && dept == null) "All Departments" else targetDept
        return "Promoted $promotedCount students from Year $fromYear to Year $toYear ($scopeMsg)"
    }

    /**
     * Bulk delete students by filters or selected list
     * Security: Only HEAD can use this
     */
    @Transactional
    fun bulkDeleteStudents(
        headId: String,
        year: Int? = null,
        dept: String? = null,
        regnos: List<String>? = null
    ): String {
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
            // Deduplicate regnos to prevent duplicate processing
            val uniqueRegnos = regnos.toSet()
            // Delete specific students by regnos
            uniqueRegnos.mapNotNull { regno ->
                val user = userRepository.findById(regno).orElse(null)
                if (user is StudentEntity) user else null
            }
        } else {
            // Delete by filters
            userRepository.findAllStudents()
                .filter { student ->
                    (year == null || student.year == year) &&
                            (dept == null || student.dept == dept) &&
                            student.gender == head.gender  // Restrict to same hostel block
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
        val deletedCount = studentsToDelete.size
        val deletedIds = studentsToDelete.map { it.id }
        userRepository.deleteAll(studentsToDelete)

        // Audit Log: Record bulk deletion
        val auditLog = com.barath.gceshostelserver.data.entity.AdminAuditLog(
            actorId = headId,
            targetId = "",  // Bulk operation, no single target
            actionType = "BULK_DELETE",
            previousValue = "Deleted: ${deletedIds.joinToString(",")}",
            newValue = "Count: $deletedCount",
            ipAddress = null
        )
        auditLogRepository.save(auditLog)

        val filterDesc = buildString {
            if (year != null) append("Year $year")
            if (dept != null) {
                if (isNotEmpty()) append(", ")
                append("Dept $dept")
            }
            if (regnos != null) append("${regnos.size} selected students")
        }

        return "Deleted $deletedCount students ($filterDesc)"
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

                isScopeMatch && (student.name.contains(query, ignoreCase = true) || student.id.contains(
                    query,
                    ignoreCase = true
                ))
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
    fun updateStudentDetails(
        headId: String,
        targetId: String,
        newYear: Int? = null,
        newDept: String? = null,
        newGender: String? = null
    ): String {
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
            it.year == 3 && it.gender == targetGender && (dept == null || it.dept == dept)
        }
        year3.forEach { it.year = 4 }
        userRepository.saveAll(year3)

        val year2 = userRepository.findAllStudents().filter {
            it.year == 2 && it.gender == targetGender && (dept == null || it.dept == dept)
        }
        year2.forEach { it.year = 3 }
        userRepository.saveAll(year2)

        val year1 = userRepository.findAllStudents().filter {
            it.year == 1 && it.gender == targetGender && (dept == null || it.dept == dept)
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

        return "Admin access transferred successfully from ${currentHead.name.ifEmpty { currentHeadId }} to ${targetUser.name.ifEmpty { targetUserId }}. Both users have been logged out."
    }

    /**
     * Get detailed student information for admin editing screen
     */
    @Transactional(readOnly = true)
    fun getStudentDetails(studentId: String): com.barath.common.dto.StudentDetailsDTO {
        val student = userRepository.getStudentOrThrow(studentId)
        val dailyStatus = dailyStatusRepository.findByStudent(student).orElse(null)
        val weeklyPlan = weeklyPlanRepository.findById(student.id).orElse(null)

        // Calculate weekly food count
        val weeklyFoodCount = weeklyPlan?.let {
            listOf(
                it.mon_bf, it.mon_ln, it.mon_dn,
                it.tue_bf, it.tue_ln, it.tue_dn,
                it.wed_bf, it.wed_ln, it.wed_dn,
                it.thu_bf, it.thu_ln, it.thu_dn,
                it.fri_bf, it.fri_ln, it.fri_dn,
                it.sat_bf, it.sat_ln, it.sat_dn,
                it.sun_bf, it.sun_ln, it.sun_dn
            ).count { meal -> meal }
        } ?: 0

        return com.barath.common.dto.StudentDetailsDTO(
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
            adminLevel = student.admin_level
        )
    }

    /**
     * Update student fields (attendance or weekly plan) with audit logging
     */
    @Transactional
    fun updateStudentField(adminId: String, request: com.barath.common.dto.AdminEditRequest): String {
        val admin = userRepository.getStudentOrThrow(adminId)
        val student = userRepository.getStudentOrThrow(request.targetUserId)

        // Permission check
        if (admin.admin_level !in listOf("HEAD", "HEAD_DEPT")) {
            throw PermissionDeniedException("Insufficient permissions to edit students")
        }

        // HEAD_DEPT scope check
        if (admin.admin_level == "HEAD_DEPT") {
            if (student.dept != admin.dept || student.year != admin.year || student.gender != admin.gender) {
                throw PermissionDeniedException("Cannot edit student from another class")
            }
        }

        when (request.field) {
            com.barath.common.dto.EditField.ATTENDANCE -> {
                val previousValue = student.attendance.toString()
                val newValue = request.attendance.toString()

                student.attendance = request.attendance ?: student.attendance
                userRepository.save(student)

                // Log the action
                val logEntry = com.barath.gceshostelserver.data.entity.AdminAuditLog(
                    actorId = adminId,
                    targetId = student.id,
                    actionType = "ATTENDANCE_EDIT",
                    previousValue = previousValue,
                    newValue = newValue
                )
                auditLogRepository.save(logEntry)

                return "Attendance updated successfully"
            }

            com.barath.common.dto.EditField.WEEKLY_PLAN -> {
                val weeklyPlan = request.weeklyPlan ?: throw ValidationException("Weekly plan data required")
                val existingPlan: com.barath.gceshostelserver.data.entity.WeeklyDietPlanEntity? =
                    weeklyPlanRepository.findById(student.id).orElse(null)

                val previousValue = existingPlan?.let { existing ->
                    "BF:${
                        listOf(
                            existing.mon_bf,
                            existing.tue_bf,
                            existing.wed_bf,
                            existing.thu_bf,
                            existing.fri_bf,
                            existing.sat_bf,
                            existing.sun_bf
                        ).count { it }
                    }, " +
                            "LN:${
                                listOf(
                                    existing.mon_ln,
                                    existing.tue_ln,
                                    existing.wed_ln,
                                    existing.thu_ln,
                                    existing.fri_ln,
                                    existing.sat_ln,
                                    existing.sun_ln
                                ).count { it }
                            }, " +
                            "DN:${
                                listOf(
                                    existing.mon_dn,
                                    existing.tue_dn,
                                    existing.wed_dn,
                                    existing.thu_dn,
                                    existing.fri_dn,
                                    existing.sat_dn,
                                    existing.sun_dn
                                ).count { it }
                            }"
                } ?: "None"

                val plan = existingPlan ?: com.barath.gceshostelserver.data.entity.WeeklyDietPlanEntity(
                    id = student.id,
                    student = student
                )

                // Update fields
                plan.mon_bf = weeklyPlan.mon_bf
                plan.mon_ln = weeklyPlan.mon_ln
                plan.mon_dn = weeklyPlan.mon_dn
                plan.tue_bf = weeklyPlan.tue_bf
                plan.tue_ln = weeklyPlan.tue_ln
                plan.tue_dn = weeklyPlan.tue_dn
                plan.wed_bf = weeklyPlan.wed_bf
                plan.wed_ln = weeklyPlan.wed_ln
                plan.wed_dn = weeklyPlan.wed_dn
                plan.thu_bf = weeklyPlan.thu_bf
                plan.thu_ln = weeklyPlan.thu_ln
                plan.thu_dn = weeklyPlan.thu_dn
                plan.fri_bf = weeklyPlan.fri_bf
                plan.fri_ln = weeklyPlan.fri_ln
                plan.fri_dn = weeklyPlan.fri_dn
                plan.sat_bf = weeklyPlan.sat_bf
                plan.sat_ln = weeklyPlan.sat_ln
                plan.sat_dn = weeklyPlan.sat_dn
                plan.sun_bf = weeklyPlan.sun_bf
                plan.sun_ln = weeklyPlan.sun_ln
                plan.sun_dn = weeklyPlan.sun_dn

                weeklyPlanRepository.save(plan)

                val newValue = "BF:${
                    listOf(
                        plan.mon_bf,
                        plan.tue_bf,
                        plan.wed_bf,
                        plan.thu_bf,
                        plan.fri_bf,
                        plan.sat_bf,
                        plan.sun_bf
                    ).count { it }
                }, " +
                        "LN:${
                            listOf(
                                plan.mon_ln,
                                plan.tue_ln,
                                plan.wed_ln,
                                plan.thu_ln,
                                plan.fri_ln,
                                plan.sat_ln,
                                plan.sun_ln
                            ).count { it }
                        }, " +
                        "DN:${
                            listOf(
                                plan.mon_dn,
                                plan.tue_dn,
                                plan.wed_dn,
                                plan.thu_dn,
                                plan.fri_dn,
                                plan.sat_dn,
                                plan.sun_dn
                            ).count { it }
                        }"

                // Log the action
                val logEntry = com.barath.gceshostelserver.data.entity.AdminAuditLog(
                    actorId = adminId,
                    targetId = student.id,
                    actionType = "WEEKLY_PLAN_EDIT",
                    previousValue = previousValue,
                    newValue = newValue
                )
                auditLogRepository.save(logEntry)

                return "Weekly plan updated successfully"
            }

            com.barath.common.dto.EditField.NEXT_DAY_MEALS -> {
                val nextDayMeals = request.nextDayMeals ?: throw ValidationException("Next day meals data required")
                val existingStatus = dailyStatusRepository.findByStudent(student).orElse(null)
                    ?: com.barath.gceshostelserver.data.entity.StudentDailyStatusEntity(
                        id = student.id,
                        student = student
                    )

                val previousValue =
                    "BF:${existingStatus.next_day_bf}, LN:${existingStatus.next_day_ln}, DN:${existingStatus.next_day_dn}"

                existingStatus.next_day_bf = nextDayMeals.next_day_bf
                existingStatus.next_day_ln = nextDayMeals.next_day_ln
                existingStatus.next_day_dn = nextDayMeals.next_day_dn

                dailyStatusRepository.save(existingStatus)

                val newValue =
                    "BF:${existingStatus.next_day_bf}, LN:${existingStatus.next_day_ln}, DN:${existingStatus.next_day_dn}"

                // Log the action
                val logEntry = com.barath.gceshostelserver.data.entity.AdminAuditLog(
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

    /**
     * Get admin log entries for a student
     */
    @Transactional(readOnly = true)
    fun getAdminLogs(studentId: String): List<com.barath.common.dto.AdminLogEntryDTO> {
        val logs = auditLogRepository.findByTargetIdAndAcknowledgedFalseOrderByTimestampDesc(studentId)
        return logs.map { log ->
            com.barath.common.dto.AdminLogEntryDTO(
                id = log.id,
                message = "Admin logged in to your profile",
                timestamp = log.timestamp.toString(),
                canClear = true
            )
        }
    }

    /**
     * Clear/acknowledge an admin log entry
     */
    @Transactional
    fun clearAdminLog(logId: Long, studentId: String): String {
        val log = auditLogRepository.findById(logId).orElseThrow {
            ResourceNotFoundException("Log Entry", logId.toString())
        }

        // Verify the log belongs to this student
        if (log.targetId != studentId) {
            throw PermissionDeniedException("Cannot clear log entry for another user")
        }

        log.acknowledged = true
        auditLogRepository.save(log)

        return "Log entry cleared"
    }
}


