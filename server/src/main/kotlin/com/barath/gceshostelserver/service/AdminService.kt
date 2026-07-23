package com.barath.gceshostelserver.service

import com.barath.common.dto.*
import com.barath.common.exception.NotAStudentException
import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ResourceNotFoundException
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.data.entity.AdminAuditLog
import com.barath.gceshostelserver.data.entity.StudentDailyStatusEntity
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.data.entity.WeeklyDietPlanEntity
import com.barath.gceshostelserver.data.entity.json.DailyMeals
import com.barath.gceshostelserver.data.entity.json.WeeklyDietPlanJson
import com.barath.gceshostelserver.repository.*
import jakarta.persistence.EntityManager
import jakarta.persistence.LockModeType
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class AdminService(
    private val userRepository: UserRepository,
    private val passwordEncoder: PasswordEncoder,
    private val fcmService: FCMService,
    private val studentRepository: StudentRepository,
    private val dailyStatusRepository: StudentDailyStatusRepository,
    private val weeklyPlanRepository: WeeklyDietPlanRepository,
    private val auditLogRepository: AdminAuditLogRepository,
    private val entityManager: EntityManager
) {


    @Transactional(readOnly = true)
    fun getStudentsForHead(
        headId: String,
        scope: String? = "global",
        filterDept: String? = null,
        filterYear: Int? = null,
        filterRole: String? = null,
        page: Int = 0,
        size: Int = 100
    ): ManagedStudentsResponse {
        val head = userRepository.getOrThrow(headId, "User")
        val role = head.role ?: "NONE"

        if (role !in listOf("HEAD", "HEAD_DEPT", "DEV_ADMIN") && role != "STAFF_ADMIN" && role != "STAFF_WARDEN") {
            throw PermissionDeniedException("Insufficient permissions to view managed students")
        }


        val targetDept: String?
        val targetYear: Int?
        val targetGender: String?

        if (role == "DEV_ADMIN") {
            targetGender = null
            targetDept = filterDept
            targetYear = filterYear
        } else if (head is StudentEntity) {
            targetGender = head.gender
            if (role == "HEAD" && scope != "class") {
                targetDept = filterDept
                targetYear = filterYear
            } else {
                targetDept = head.dept
                targetYear = head.year
            }
        } else if (head is com.barath.gceshostelserver.data.entity.StaffEntity) {
            // Staff logic
            targetGender = if (role == "STAFF_WARDEN") head.gender else null // Warden only sees own gender
            targetDept = filterDept
            targetYear = filterYear
        } else {
            targetGender = null
            targetDept = filterDept
            targetYear = filterYear
        }

        val students = userRepository.findManagedStudentDTOs(
            dept = targetDept,
            year = targetYear,
            gender = targetGender,
            role = filterRole,
            headId = headId,
            pageable = org.springframework.data.domain.PageRequest.of(page, size)
        )

        val totalCount = userRepository.countManagedStudents(
            dept = targetDept,
            year = targetYear,
            gender = targetGender,
            role = filterRole,
            headId = headId
        ).toInt()

        val classInfo = when {
            role == "DEV_ADMIN" || role == "HEAD" || role == "STAFF_ADMIN" || role == "STAFF_WARDEN" -> {
                val d = targetDept ?: "All Depts"
                val y = targetYear?.let { "Year $it" } ?: "All Years"
                val r = filterRole?.let { "Role $it" } ?: "All Roles"
                if (role == "DEV_ADMIN") "DEV View: $d - $y - $r" else "Global View: $d - $y - $r"
            }

            head is StudentEntity -> "${head.dept} - Year ${head.year} - ${head.gender}${filterRole?.let { " - $it" } ?: ""}"
            else -> "Staff View"
        }

        val isTruncated = ((page + 1) * size) < totalCount

        return ManagedStudentsResponse(
            students = students,
            classInfo = classInfo,
            totalCount = totalCount,
            isTruncated = isTruncated
        )
    }

    @Transactional(readOnly = true)
    fun getStaffs(adminId: String): ManagedStaffsResponse {
        val admin = userRepository.getOrThrow(adminId, "User")
        val role = admin.role ?: "NONE"
        
        if (role != "STAFF_ADMIN" && role != "DEV_ADMIN") {
            throw PermissionDeniedException("Only STAFF_ADMIN can view staff members")
        }
        
        val staffs = userRepository.findManagedStaffDTOs().filter { it.id != adminId }
        return ManagedStaffsResponse(staffs = staffs)
    }

    @Transactional
    fun addStaff(adminId: String, request: AddStaffRequest): String {
        val admin = userRepository.getOrThrow(adminId, "User")
        val role = admin.role ?: "NONE"
        
        if (role != "STAFF_ADMIN" && role != "DEV_ADMIN") {
            throw PermissionDeniedException("Only STAFF_ADMIN can add staff members")
        }
        
        if (request.id.isBlank() || request.name.isBlank() || request.role.isBlank()) {
            throw ValidationException("Staff ID, Name, and Role are mandatory")
        }
        
        if (userRepository.existsById(request.id)) {
            throw ValidationException("User with ID ${request.id} already exists")
        }
        
        val staff = com.barath.gceshostelserver.data.entity.StaffEntity(
            id = request.id,
            name = request.name,
            password = passwordEncoder.encode(request.id),
            role = request.role,
            gender = request.gender,
            department = request.department,
            phoneNumber = request.phoneNumber
        )
        
        userRepository.save(staff)
        return "Staff ${request.name} (${request.id}) added successfully."
    }

    @Transactional
    fun updateStaff(adminId: String, request: UpdateStaffRequest): String {
        val admin = userRepository.getOrThrow(adminId, "User")
        val adminRole = admin.role ?: "NONE"
        
        if (adminRole != "STAFF_ADMIN" && adminRole != "DEV_ADMIN") {
            throw PermissionDeniedException("Only STAFF_ADMIN can update staff members")
        }
        
        val targetUser = userRepository.getOrThrow(request.targetId, "Staff")
        if (targetUser !is com.barath.gceshostelserver.data.entity.StaffEntity) {
            throw ValidationException("Target user is not a staff member")
        }
        
        if ((targetUser.role == "HEAD" || targetUser.role == "DEV_ADMIN") && targetUser.id != admin.id) {
            throw PermissionDeniedException("Cannot modify other HEAD or DEV_ADMIN staff")
        }
        
        request.role?.let { targetUser.role = it }
        request.gender?.let { targetUser.gender = it }
        request.department?.let { targetUser.department = it }
        request.phoneNumber?.let { targetUser.phoneNumber = it }
        
        userRepository.save(targetUser)
        return "Staff details for ${targetUser.name} updated successfully."
    }

    @Transactional
    fun removeStaff(adminId: String, targetId: String): String {
        val admin = userRepository.getOrThrow(adminId, "User")
        val adminRole = admin.role ?: "NONE"
        
        if (adminRole != "STAFF_ADMIN" && adminRole != "DEV_ADMIN") {
            throw PermissionDeniedException("Only STAFF_ADMIN can remove staff members")
        }
        
        val targetUser = userRepository.getOrThrow(targetId, "Staff")
        if (targetUser !is com.barath.gceshostelserver.data.entity.StaffEntity) {
            throw ValidationException("Target user is not a staff member")
        }
        
        if (targetUser.role == "HEAD" || targetUser.role == "DEV_ADMIN") {
            throw PermissionDeniedException("Cannot remove HEAD or DEV_ADMIN staff")
        }
        
        userRepository.delete(targetUser)
        return "Staff ${targetUser.name} removed successfully."
    }



    @Transactional
    fun addSkeletonStudent(headId: String, regno: String): String {
        val head = userRepository.getOrThrow(headId, "User")
        val role = head.role ?: "NONE"

        if (role !in listOf("HEAD", "HEAD_DEPT", "DEV_ADMIN") && role != "STAFF_ADMIN") {
            throw PermissionDeniedException("Only HEAD_DEPT or higher can add users")
        }

        val (dept, year, gender) = if (head is StudentEntity) {
            Triple(head.dept, head.year, head.gender)
        } else {
            // Default for staff adding skeleton? Maybe they pass params? 
            // Staff using addSkeleton might be tricky if params aren't passed.
            // Assuming this API is used within a context where students are being added to a specific class.
            // But here params are just regno.
            // If Head is Staff, we might need default values or throw error if not provided.
            // BUT existing API signature doesn't take dept/year/gender.
            // Staff should use `addSingleStudent` or `addBundle`.
            // For now, if Staff calls this, default to... placeholder? Or fail?
            if (role == "STAFF_ADMIN") throw ValidationException("Staff must use 'Add Single Student' to provide full details")
            Triple("Unknown", 1, "MALE") // Unreachable for StudentEntity path
        }


        if (regno.isBlank()) {
            throw ValidationException("Registration number cannot be empty")
        }


        if (userRepository.existsById(regno)) {
            throw ValidationException("User with RegNo $regno already exists")
        }


        val skeletonStudent = StudentEntity(
            id = regno,
            name = "Student $regno",
            password = passwordEncoder.encode(regno),
            dept = dept,
            year = year,
            gender = gender,
            admin_level = "NONE",
            isProfileComplete = false,
            studentType = StudentEntity.detectStudentType(regno)
        )

        userRepository.save(skeletonStudent)

        return "Student $regno added successfully. Default password: $regno"
    }


    @Transactional
    fun addSingleStudent(
        headId: String,
        regno: String,
        dept: String,
        year: Int,
        gender: String
    ): String {
        val head = userRepository.getOrThrow(headId, "User")
        val role = head.role ?: "NONE"

        if (role != "HEAD" && role != "STAFF_ADMIN" && role != "DEV_ADMIN") {
            throw PermissionDeniedException("Only HEAD can add students with full details")
        }

        if (head is StudentEntity && role != "DEV_ADMIN") {
            if (gender != head.gender) {
                throw ValidationException("Cannot add student to a different gender block")
            }
        }
        // Staff can add any gender


        if (regno.isBlank()) {
            throw ValidationException("Registration number cannot be empty")
        }


        if (userRepository.existsById(regno)) {
            throw ValidationException("User with RegNo $regno already exists")
        }


        val student = StudentEntity(
            id = regno,
            name = "Student $regno",
            password = passwordEncoder.encode(regno),
            dept = dept,
            year = year,
            gender = gender,
            admin_level = "NONE",
            isProfileComplete = false,
            studentType = StudentEntity.detectStudentType(regno)
        )

        userRepository.save(student)

        return "Student $regno added successfully"
    }


    @Transactional
    fun addBundleStudents(
        headId: String,
        startRegNo: String,
        endRegNo: String,
        dept: String,
        year: Int,
        gender: String,
        excludeRegNos: List<String> = emptyList()
    ): String {

        val head = userRepository.getOrThrow(headId, "User")
        val role = head.role ?: "NONE"
        if (role != "HEAD" && role != "STAFF_ADMIN" && role != "DEV_ADMIN") {
            throw PermissionDeniedException("Only HEAD can use bulk add")
        }

        if (head is StudentEntity && head.gender != gender && role != "DEV_ADMIN") {
            throw PermissionDeniedException("Cannot add students to different gender block")
        }

        val regex = Regex("([a-zA-Z0-9]*?)([0-9]+)$")
        val startMatch = regex.find(startRegNo) ?: throw ValidationException("Invalid start")
        val endMatch = regex.find(endRegNo) ?: throw ValidationException("Invalid end")

        val prefix = startMatch.groupValues[1]
        val startNum = startMatch.groupValues[2].toLong()
        val endNum = endMatch.groupValues[2].toLong()

        if (startNum > endNum) throw ValidationException("Invalid range")

        val length = startMatch.groupValues[2].length


        val allIds = (startNum..endNum).map {
            val numStr = it.toString().padStart(length, '0')
            "$prefix$numStr"
        }


        val existing = userRepository.findAllById(allIds).map { it.id }.toSet()
        val excluded = excludeRegNos.map { it.trim().uppercase() }.toSet()

        val toCreate = allIds.filter { it !in existing && it !in excluded }


        val students = toCreate.parallelStream().map { id ->
            StudentEntity(
                id = id,
                name = "Student $id",
                password = passwordEncoder.encode(id),
                dept = dept,
                year = year,
                gender = gender,
                admin_level = "NONE",
                isProfileComplete = false,
                studentType = StudentEntity.detectStudentType(id)
            )
        }.toList()


        userRepository.saveAll(students)

        return "Added ${students.size}, skipped ${existing.size}"
    }


    @Transactional
    fun removeStudent(headId: String, regno: String): String {
        val head = userRepository.getOrThrow(headId, "User")
        val role = head.role ?: "NONE"

        if (role != "DEV_ADMIN" && role != "STAFF_ADMIN") {
            throw PermissionDeniedException("Only admins can remove users")
        }

        val student = userRepository.findById(regno).orElseThrow {
            ResourceNotFoundException("Student", regno)
        }

        if (student !is StudentEntity) {
            throw NotAStudentException(regno)
        }

        if (head is StudentEntity && role != "DEV_ADMIN") {
            if (role != "HEAD") {
                if (student.year != head.year ||
                    student.dept != head.dept ||
                    student.gender != head.gender
                ) {
                    throw PermissionDeniedException("Cannot remove student from another class")
                }
            }
        }
        // STAFF_ADMIN can remove any student


        if (student.admin_level != "NONE") {
            throw PermissionDeniedException("Cannot remove users with admin privileges")
        }


        try {
            if (student.fcmToken != null) {
                fcmService.sendNotification(
                    targetUserId = student.id,
                    title = "Account Removed",
                    body = "Your account has been removed by your class representative."
                )


                fcmService.sendDataNotification(
                    targetUserId = student.id,
                    data = mapOf(
                        "action" to "FORCE_LOGOUT",
                        "reason" to "Account deleted by admin"
                    )
                )
            }
        } catch (e: Exception) {

            println("Failed to send logout notification to $regno: ${e.message}")
        }

        userRepository.delete(student)

        return "Student $regno removed successfully"
    }


    @Transactional
    fun completeUserProfile(userId: String, fullName: String): String {
        val user = userRepository.getOrThrow(userId, "User")


        if (fullName.isBlank()) {
            throw ValidationException("Name cannot be empty")
        }


        user.name = fullName.trim()
        user.isProfileComplete = true

        userRepository.save(user)

        return "Profile completed successfully"
    }

    @Transactional(readOnly = true)
    fun checkProfileStatus(userId: String): Boolean {
        val user = userRepository.getOrThrow(userId, "User")
        return (user as? StudentEntity)?.isProfileComplete ?: true
    }


    @Transactional
    fun promoteStudentsYear(headId: String, fromYear: Int, toYear: Int, dept: String? = null): String {
        val head = userRepository.getOrThrow(headId, "User")
        val role = head.role ?: "NONE"

        if (fromYear !in 1..4 || toYear < 1 || toYear > 4) {
            throw ValidationException("Year must be between 1 and 4")
        }

        if (toYear <= fromYear) {
            throw ValidationException("Target year must be greater than current year")
        }


        val targetDept: String?

        if (role == "HEAD" || role == "STAFF_ADMIN" || role == "DEV_ADMIN") {
            targetDept = dept
        } else if (role == "HEAD_DEPT") {
            if (head !is StudentEntity) throw PermissionDeniedException("Invalid state") // Should not happen for STAFF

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


        val queryStr = StringBuilder("SELECT s FROM StudentEntity s WHERE s.year = :year")
        if (targetDept != null) {
            queryStr.append(" AND s.dept = :dept")
        }

        val lockQuery = entityManager.createQuery(
            queryStr.toString(),
            StudentEntity::class.java
        )
        lockQuery.setParameter("year", toYear)
        if (targetDept != null) {
            lockQuery.setParameter("dept", targetDept)
        }
        lockQuery.setLockMode(LockModeType.PESSIMISTIC_WRITE)
        val lockedStudents = lockQuery.resultList

        if (lockedStudents.isNotEmpty()) {
            val scopeDesc = targetDept ?: "All Departments"
            throw ValidationException(
                "Cannot promote Year $fromYear to Year $toYear. Year $toYear already contains ${lockedStudents.size} students ($scopeDesc). " +
                        "Please delete or promote existing Year $toYear students first."
            )
        }


        val studentsToPromoteIds = if (targetDept == null) {
            studentRepository.findStudentIdsForPromotionGlobal(fromYear)
        } else {
            studentRepository.findStudentIdsForPromotionByDept(fromYear, targetDept)
        }

        if (studentsToPromoteIds.isEmpty()) {
            return "No students found matching criteria (Year $fromYear${if (targetDept != null) ", $targetDept" else ""})"
        }


        val promotedCount = if (targetDept == null) {
            studentRepository.bulkPromoteStudentsGlobal(fromYear, toYear)
        } else {
            studentRepository.bulkPromoteStudentsByDept(fromYear, toYear, targetDept)
        }


        val auditLog = AdminAuditLog(
            actorId = headId,
            targetId = null,
            actionType = "BULK_PROMOTE",
            previousValue = "Year $fromYear: ${studentsToPromoteIds.joinToString(",")}",
            newValue = "Year $toYear",
            ipAddress = null
        )
        auditLogRepository.save(auditLog)

        // Send Notification
        val tokens = studentRepository.findTokensByUserIds(studentsToPromoteIds)
        if (tokens.isNotEmpty()) {
            fcmService.sendMulticastNotification(
                tokens = tokens,
                title = "Congratulation you have been promoted", // As requested by user
                body = "You have been promoted to Year $toYear. Please reload or wait for auto-update.",
                data = mapOf(
                    "action" to "PROMOTION",
                    "newYear" to toYear.toString()
                )
            )
        }

        val scopeMsg = targetDept ?: "All Departments"
        return "Promoted $promotedCount students from Year $fromYear to Year $toYear ($scopeMsg)"
    }


    @Transactional
    fun bulkDeleteStudents(
        headId: String,
        year: Int? = null,
        dept: String? = null,
        regnos: List<String>? = null
    ): String {
        val head = userRepository.getOrThrow(headId, "User")
        val role = head.role ?: "NONE"

        if (role != "STAFF_ADMIN" && role != "DEV_ADMIN") {
            throw PermissionDeniedException("Only admins can perform bulk delete operations")
        }


        if (year == null && dept == null && regnos.isNullOrEmpty()) {
            throw ValidationException("Must provide either year/dept filters or specific student IDs")
        }

        val targetGender = if (head is StudentEntity && role != "DEV_ADMIN") head.gender else null

        val studentIds: List<String> = if (!regnos.isNullOrEmpty()) {
            // Resolve roll numbers to user IDs via lightweight queries
            regnos.toSet().mapNotNull { regno ->
                val user = userRepository.findByIdentifier(regno.trim().uppercase())
                if (user is StudentEntity) user.id else null
            }
        } else {
            studentRepository.findStudentIdsForBulkDelete(
                gender = targetGender,
                dept = dept,
                year = year
            )
        }

        if (studentIds.isEmpty()) {
            return "No students found matching deletion criteria"
        }

        // Lightweight FCM token fetch (avoids loading full entities)
        val tokenRows = userRepository.findFcmTokensByIds(studentIds)
        val tokens = tokenRows.mapNotNull { it[1] as? String }.filter { it.isNotBlank() }
        if (tokens.isNotEmpty()) {
            try {
                fcmService.sendMulticastNotification(
                    tokens = tokens,
                    title = "Account Removed",
                    body = "Your account has been removed by your class representative.",
                    data = mapOf(
                        "action" to "FORCE_LOGOUT",
                        "reason" to "Account deleted by admin"
                    )
                )
            } catch (e: Exception) {
                println("Failed to send bulk logout notifications: ${e.message}")
            }
        }

        // Native batch delete — handles all cascade tables in bulk SQL
        userRepository.bulkDeleteActiveTokens(studentIds)
        userRepository.bulkDeletePermanentSubscriptions(studentIds)
        userRepository.bulkDeleteDietPlans(studentIds)
        userRepository.bulkDeleteDailyStatus(studentIds)
        userRepository.bulkDeleteStudentRecords(studentIds)
        val deletedUsers = userRepository.bulkDeleteUserRecords(studentIds)

        val auditLog = AdminAuditLog(
            actorId = headId,
            targetId = null,
            actionType = "BULK_DELETE",
            previousValue = "Deleted: ${studentIds.joinToString(",")}",
            newValue = "Count: $deletedUsers",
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

        return "Deleted $deletedUsers students ($filterDesc)"
    }


    @Transactional(readOnly = true)
    fun searchStudents(headId: String, query: String): ManagedStudentsResponse {
        val head = userRepository.getOrThrow(headId, "User")
        val role = head.role ?: "NONE"

        if (role !in listOf("HEAD", "HEAD_DEPT", "DEV_ADMIN") && role != "STAFF_ADMIN" && role != "STAFF_WARDEN") {
            throw PermissionDeniedException("Insufficient permissions to search students")
        }


        val targetDept: String?
        val targetYear: Int?
        val targetGender: String?

        if (role == "DEV_ADMIN") {
            targetDept = null
            targetYear = null
            targetGender = null
        } else if (head is StudentEntity) {
            targetDept = if (role == "HEAD") null else head.dept
            targetYear = if (role == "HEAD") null else head.year
            targetGender = head.gender
        } else if (head is com.barath.gceshostelserver.data.entity.StaffEntity) {
            targetDept = null
            targetYear = null
            targetGender = if (role == "STAFF_WARDEN") head.gender else null
        } else {
            targetDept = null
            targetYear = null
            targetGender = null
        }

        val allMatches = userRepository.searchUsersScoped(query, targetDept, targetYear, targetGender)

        val dtos = allMatches.map { student ->
            ManagedStudentDTO(
                id = student.id,
                name = student.name,
                isProfileComplete = student.isProfileComplete,
                year = student.year,
                dept = student.dept,
                gender = student.gender,
                adminLevel = student.admin_level,
                isEnabled = student.isEnabled,
                attendance = student.attendance,
                isVerified = student.studentDailyStatus?.isVerified ?: false,
                registerNumber = student.registerNumber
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
        newGender: String? = null,
        newRegisterNumber: String? = null
    ): String {
        val head = userRepository.getOrThrow(headId, "User")
        val role = head.role ?: "NONE"
        val student = userRepository.getStudentOrThrow(targetId)

        if (role == "HEAD" || role == "STAFF_ADMIN" || role == "DEV_ADMIN") {
            // Allowed
        } else if (role == "HEAD_DEPT") {
            if (head is StudentEntity) {
                if (student.dept != head.dept || student.year != head.year || student.gender != head.gender) {
                    throw PermissionDeniedException("Cannot edit student from another class")
                }
            } else {
                // Should not happen, HEAD_DEPT is student role
            }
        } else {
            throw PermissionDeniedException("Insufficient permissions to update student details")
        }


        newYear?.let {
            if (it < 1 || it > 4) throw ValidationException("Year must be between 1 and 4")
            student.year = it
        }
        newDept?.let { student.dept = it }
        newGender?.let { student.gender = it }
        newRegisterNumber?.let { regNo ->
            if (userRepository.findByRegisterNumber(regNo) != null) {
                throw ValidationException("Register number $regNo is already assigned to another student")
            }
            student.registerNumber = regNo
        }

        userRepository.save(student)
        return "Student details updated successfully"
    }

    @Transactional
    fun bulkUpdateRegisterNumbers(headId: String, mappings: List<RegisterNumberMapping>): String {
        val head = userRepository.getOrThrow(headId, "User")
        val role = head.role ?: "NONE"
        if (role != "STAFF_ADMIN" && role != "DEV_ADMIN") {
            throw PermissionDeniedException("Only admins can perform bulk updates")
        }

        val toUpdate = mutableListOf<StudentEntity>()
        var skippedCount = 0
        val errors = mutableListOf<String>()

        for (mapping in mappings) {
            val roll = mapping.rollNo.trim().uppercase()
            val reg = mapping.registerNo.trim()
            if (roll.isBlank() || reg.isBlank()) continue

            val student = userRepository.findByIdentifier(roll) as? StudentEntity
            if (student == null) {
                errors.add("Student with RollNo $roll not found")
                skippedCount++
                continue
            }

            // Check if register number is already in use by someone else
            val existing = userRepository.findByRegisterNumber(reg)
            if (existing != null && existing.id != student.id) {
                errors.add("Register number $reg already in use (for RollNo ${existing.id})")
                skippedCount++
                continue
            }

            student.registerNumber = reg
            toUpdate.add(student)
        }

        // Batch save all at once
        userRepository.saveAll(toUpdate)

        val errorMsg = if (errors.isNotEmpty()) " Errors: ${errors.joinToString("; ")}" else ""
        return "Successfully updated ${toUpdate.size} students. Skipped $skippedCount.$errorMsg"
    }

    @Transactional
    fun updateUserRole(headId: String, targetId: String, newRole: String): String {
        val head = userRepository.getOrThrow(headId, "User")
        val role = head.role ?: "NONE"

        if (role !in listOf("HEAD", "STAFF_ADMIN", "HEAD_DEPT", "DEV_ADMIN")) {
            throw PermissionDeniedException("Insufficient permissions to change user roles")
        }

        val targetUser = userRepository.getStudentOrThrow(targetId)


        if ((targetUser.admin_level == "HEAD" || targetUser.admin_level == "DEV_ADMIN") && targetUser.id != head.id) {
            throw PermissionDeniedException("Cannot modify other HEAD or DEV_ADMIN admins")
        }

        if (role == "HEAD_DEPT") {
            if (head is StudentEntity) {
                if (targetUser.dept != head.dept || targetUser.year != head.year || targetUser.gender != head.gender) {
                    throw PermissionDeniedException("Cannot change role of student from another class")
                }
            }
            if (targetUser.admin_level == "HEAD_DEPT" && targetUser.id != head.id) {
                throw PermissionDeniedException("Cannot modify other Class Reps")
            }
        }

        val validRoles = listOf("NONE", "HEAD_DEPT", "NORMAL")
        if (newRole !in validRoles) {
            throw ValidationException("Invalid role: $newRole")
        }


        if (newRole == "HEAD_DEPT") {
            val existingRep = userRepository.findByDeptAndYearAndGenderAndAdminLevel(
                dept = targetUser.dept,
                year = targetUser.year,
                gender = targetUser.gender,
                adminLevel = "HEAD_DEPT"
            )

            if (existingRep != null && existingRep.id != targetUser.id) {
                throw ValidationException("A Class Representative (${existingRep.name}) already exists for ${targetUser.dept} Year ${targetUser.year}")
            }
        }

        targetUser.admin_level = newRole
        userRepository.save(targetUser)

        try {
            if (targetUser.fcmToken != null) {
                fcmService.sendDataNotification(
                    targetUserId = targetUser.id,
                    data = mapOf(
                        "action" to "ROLE_UPDATED",
                        "newRole" to newRole
                    )
                )
            }
        } catch (e: Exception) {
            println("Failed to send role update notification to ${targetUser.id}: ${e.message}")
        }

        return "User role updated to $newRole"
    }


    @Transactional(readOnly = true)
    fun getStudentCounts(headId: String, dept: String? = null): StudentCountResponse {
        val head = userRepository.getOrThrow(headId, "User")
        val role = head.role ?: "NONE"

        if (role !in listOf("HEAD", "HEAD_DEPT", "DEV_ADMIN") && role != "STAFF_ADMIN" && role != "STAFF_WARDEN") {
            throw PermissionDeniedException("Insufficient permissions")
        }

        val targetDept: String?
        val targetGender: String

        if (role == "DEV_ADMIN") {
            targetGender = "MALE" // bypass gender for total counts context
            targetDept = dept
        } else if (head is StudentEntity) {
            targetGender = head.gender
            if (role == "HEAD") {
                targetDept = dept
            } else {
                if (dept != null && dept != head.dept) {
                    throw PermissionDeniedException("Cannot view counts for another department")
                }
                targetDept = head.dept
            }
        } else if (head is com.barath.gceshostelserver.data.entity.StaffEntity) {
            targetGender = if (role == "STAFF_WARDEN") head.gender ?: "MALE" else "MALE" 
            targetDept = dept
        } else {
            // Unreachable
            targetGender = "MALE" 
            targetDept = dept
        }

        val results = if (targetDept != null) {
            studentRepository.countByYearDeptGender(targetDept, targetGender)
        } else {
            studentRepository.countByYearGender(targetGender)
        }

        val counts = results.map { row ->
            YearCountDTO(
                year = (row[0] as? Number)?.toInt() ?: 0,
                count = (row[1] as? Number)?.toInt() ?: 0
            )
        }

        val totalCount = counts.sumOf { it.count }
        val scope = if (targetDept != null) "$targetDept - $targetGender" else "All Departments - $targetGender"

        return StudentCountResponse(
            counts = counts,
            totalCount = totalCount,
            scope = scope
        )
    }


    @Transactional
    fun deleteFinalYearStudents(headId: String, dept: String? = null, confirmation: String): String {
        val head = userRepository.getOrThrow(headId, "User")

        val role = head.role ?: "NONE"
        if (role != "HEAD" && role != "STAFF_ADMIN" && role != "DEV_ADMIN") {
            throw PermissionDeniedException("Only HEAD can delete final year students")
        }

        if (confirmation != "DELETE YEAR 4") {
            throw ValidationException("Incorrect confirmation text. Please type 'DELETE YEAR 4'")
        }

        val targetGender = if (head is StudentEntity && role != "DEV_ADMIN") head.gender else null


        val studentIds = studentRepository.findStudentIdsForBulkDelete(
            gender = targetGender,
            dept = dept,
            year = 4
        )

        if (studentIds.isEmpty()) {
            return "No final year students found for deletion"
        }

        // Send individual FCM notifications via lightweight query
        val tokenRows = userRepository.findFcmTokensByIds(studentIds)
        tokenRows.forEach { row ->
            val id = row[0] as? String ?: return@forEach
            val token = row[1] as? String
            if (!token.isNullOrBlank()) {
                try {
                    fcmService.sendDataNotification(
                        targetUserId = id,
                        data = mapOf(
                            "action" to "FORCE_LOGOUT",
                            "reason" to "Graduated - Account removed by admin"
                        )
                    )
                } catch (e: Exception) {
                    println("Failed to send logout notification: $e.message")
                }
            }
        }

        // Native batch delete
        userRepository.bulkDeleteActiveTokens(studentIds)
        userRepository.bulkDeletePermanentSubscriptions(studentIds)
        userRepository.bulkDeleteDietPlans(studentIds)
        userRepository.bulkDeleteDailyStatus(studentIds)
        userRepository.bulkDeleteStudentRecords(studentIds)
        val deletedUsers = userRepository.bulkDeleteUserRecords(studentIds)

        val deptDesc = dept ?: "All Departments"
        return "Deleted $deletedUsers final year students ($deptDesc)"
    }


    @Transactional
    fun cascadePromotion(headId: String, dept: String? = null, confirmation: String): String {
        val head = userRepository.getOrThrow(headId, "User")
        val role = head.role ?: "NONE"

        if (role != "HEAD" && role != "STAFF_ADMIN" && role != "DEV_ADMIN") {
            throw PermissionDeniedException("Only HEAD can perform cascade promotion")
        }

        if (confirmation != "DELETE YEAR 4") {
            throw ValidationException("Incorrect confirmation text. Please type 'DELETE YEAR 4'")
        }

        val targetGender = if (head is StudentEntity && role != "DEV_ADMIN") head.gender else null


        val year4Ids = studentRepository.findStudentIdsForBulkDelete(
            gender = targetGender,
            dept = dept,
            year = 4
        )

        // Notify year 4 students before deletion
        if (year4Ids.isNotEmpty()) {
            val tokenRows = userRepository.findFcmTokensByIds(year4Ids)
            tokenRows.forEach { row ->
                val id = row[0] as? String ?: return@forEach
                val token = row[1] as? String
                if (!token.isNullOrBlank()) {
                    try {
                        fcmService.sendDataNotification(
                            targetUserId = id,
                            data = mapOf(
                                "action" to "FORCE_LOGOUT",
                                "reason" to "Graduated - Account removed by admin"
                            )
                        )
                    } catch (e: Exception) {
                        println("Failed to send logout notification: $e.message")
                    }
                }
            }

            // Native batch delete year 4 students
            userRepository.bulkDeleteActiveTokens(year4Ids)
            userRepository.bulkDeletePermanentSubscriptions(year4Ids)
            userRepository.bulkDeleteDietPlans(year4Ids)
            userRepository.bulkDeleteDailyStatus(year4Ids)
            userRepository.bulkDeleteStudentRecords(year4Ids)
            userRepository.bulkDeleteUserRecords(year4Ids)
        }
        val deletedCount = year4Ids.size


        var p3 = 0
        var p2 = 0
        var p1 = 0

        if (targetGender != null) {
            if (dept != null) {
                p3 = studentRepository.bulkPromoteStudentsByDept(3, 4, targetGender, dept)
                p2 = studentRepository.bulkPromoteStudentsByDept(2, 3, targetGender, dept)
                p1 = studentRepository.bulkPromoteStudentsByDept(1, 2, targetGender, dept)
            } else {
                p3 = studentRepository.bulkPromoteStudentsGlobal(3, 4, targetGender)
                p2 = studentRepository.bulkPromoteStudentsGlobal(2, 3, targetGender)
                p1 = studentRepository.bulkPromoteStudentsGlobal(1, 2, targetGender)
            }
        } else {
            if (dept != null) {
                p3 = studentRepository.bulkPromoteStudentsByDept(3, 4, dept)
                p2 = studentRepository.bulkPromoteStudentsByDept(2, 3, dept)
                p1 = studentRepository.bulkPromoteStudentsByDept(1, 2, dept)
            } else {
                p3 = studentRepository.bulkPromoteStudentsGlobal(3, 4)
                p2 = studentRepository.bulkPromoteStudentsGlobal(2, 3)
                p1 = studentRepository.bulkPromoteStudentsGlobal(1, 2)
            }
        }

        val deptDesc = dept ?: "All Departments"
        return "Cascade Complete ($deptDesc): Deleted $deletedCount Year 4s. Promoted: Y3->Y4 ($p3), Y2->Y3 ($p2), Y1->Y2 ($p1)"
    }


    @Transactional
    fun transferAdminAccess(currentHeadId: String, targetUserId: String, confirmation: String): String {

        val currentHead = userRepository.getStudentOrThrow(currentHeadId)
        val role = currentHead.role ?: "NONE"

        if (role != "HEAD" && role != "STAFF_ADMIN" && role != "DEV_ADMIN") {
            throw PermissionDeniedException("Only HEAD can transfer admin access")
        }


        if (confirmation != "TRANSFER ADMIN ACCESS") {
            throw ValidationException("Incorrect confirmation text. Please type 'TRANSFER ADMIN ACCESS'")
        }


        if (currentHeadId == targetUserId) {
            throw ValidationException("Cannot transfer admin access to yourself")
        }


        val targetUser = studentRepository.findById(targetUserId).orElse(null)
            ?: throw ValidationException("Target user not found")

        if (targetUser.gender != currentHead.gender) {
            throw ValidationException("Target user is not in the same gender group (${currentHead.gender})")
        }


        if (targetUser.admin_level == "HEAD") {
            throw ValidationException("Target user is already a HEAD. Cannot transfer to existing HEAD.")
        }


        currentHead.admin_level = "NONE"
        targetUser.admin_level = "HEAD"

        studentRepository.save(currentHead)
        studentRepository.save(targetUser)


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


    @Transactional(readOnly = true)
    fun getStudentDetails(studentId: String): StudentDetailsDTO {
        val student = userRepository.getStudentOrThrow(studentId)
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
            permanent_tokens = student.permanentTokens.toList()
        )
    }


    @Transactional
    fun updateStudentField(adminId: String, request: AdminEditRequest): String {
        val admin = userRepository.getStudentOrThrow(adminId)
        val student = userRepository.getStudentOrThrow(request.targetUserId)
        val adminRole = admin.role ?: "NONE"

        if (adminRole != "DEV_ADMIN" && admin.admin_level !in listOf("HEAD", "HEAD_DEPT")) {
            throw PermissionDeniedException("Insufficient permissions to edit students")
        }


        if (admin.admin_level == "HEAD_DEPT") {
            if (student.dept != admin.dept || student.year != admin.year || student.gender != admin.gender) {
                throw PermissionDeniedException("Cannot edit student from another class")
            }
        }

        when (request.field) {
            EditField.ATTENDANCE -> {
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
                    monday = DailyMeals(
                        weeklyPlan.mon_bf,
                        weeklyPlan.mon_ln,
                        weeklyPlan.mon_dn
                    ),
                    tuesday = DailyMeals(
                        weeklyPlan.tue_bf,
                        weeklyPlan.tue_ln,
                        weeklyPlan.tue_dn
                    ),
                    wednesday = DailyMeals(
                        weeklyPlan.wed_bf,
                        weeklyPlan.wed_ln,
                        weeklyPlan.wed_dn
                    ),
                    thursday = DailyMeals(
                        weeklyPlan.thu_bf,
                        weeklyPlan.thu_ln,
                        weeklyPlan.thu_dn
                    ),
                    friday = DailyMeals(
                        weeklyPlan.fri_bf,
                        weeklyPlan.fri_ln,
                        weeklyPlan.fri_dn
                    ),
                    saturday = DailyMeals(
                        weeklyPlan.sat_bf,
                        weeklyPlan.sat_ln,
                        weeklyPlan.sat_dn
                    ),
                    sunday = DailyMeals(
                        weeklyPlan.sun_bf,
                        weeklyPlan.sun_ln,
                        weeklyPlan.sun_dn
                    )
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

                val previousValue =
                    "BF:${existingStatus.next_day_bf}, LN:${existingStatus.next_day_ln}, DN:${existingStatus.next_day_dn}"

                existingStatus.next_day_bf = nextDayMeals.next_day_bf
                existingStatus.next_day_ln = nextDayMeals.next_day_ln
                existingStatus.next_day_dn = nextDayMeals.next_day_dn

                dailyStatusRepository.save(existingStatus)

                val newValue =
                    "BF:${existingStatus.next_day_bf}, LN:${existingStatus.next_day_ln}, DN:${existingStatus.next_day_dn}"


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


    @Transactional(readOnly = true)
    fun getAdminLogs(studentId: String): List<AdminLogEntryDTO> {
        val logs = auditLogRepository.findByTargetIdAndAcknowledgedFalseOrderByTimestampDesc(studentId)

        // Batch-fetch all actor names in a single query instead of N+1
        val actorIds = logs.map { it.actorId }.distinct()
        val actorsById = if (actorIds.isNotEmpty()) {
            userRepository.findAllById(actorIds).associateBy { it.id }
        } else {
            emptyMap()
        }

        return logs.map { log ->
            val actor = actorsById[log.actorId]
            val actorName = actor?.name ?: log.actorId
            val actorRole = actor?.role ?: "Admin"
            val actionDesc = when (log.actionType) {
                "ATTENDANCE_EDIT" -> "Attendance status modified from '${log.previousValue}' to '${log.newValue}'"
                "WEEKLY_PLAN_EDIT" -> "Weekly meal plan modified from '${log.previousValue}' to '${log.newValue}'"
                "NEXT_DAY_MEALS_EDIT" -> "Tomorrow's meal plan modified from '${log.previousValue}' to '${log.newValue}'"
                else -> "${log.actionType} modified from '${log.previousValue}' to '${log.newValue}'"
            }
            AdminLogEntryDTO(
                id = log.id,
                message = "$actionDesc by $actorName ($actorRole)",
                timestamp = log.timestamp.toString(),
                canClear = true
            )
        }
    }

    @Transactional(readOnly = true)
    fun getStudentAuditLogs(studentId: String): List<AdminLogEntryDTO> {
        return getAdminLogs(studentId)
    }


    @Transactional
    fun clearAdminLog(logId: Long, studentId: String): String {
        val log = auditLogRepository.findById(logId).orElseThrow {
            ResourceNotFoundException("Log Entry", logId.toString())
        }


        if (log.targetId != studentId) {
            throw PermissionDeniedException("Cannot clear log entry for another user")
        }

        log.acknowledged = true
        auditLogRepository.save(log)

        return "Log entry cleared"
    }
}


