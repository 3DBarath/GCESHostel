package com.barath.gceshostelserver.service

import com.barath.common.dto.ManagedStudentDTO
import com.barath.common.dto.ManagedStudentsResponse
import com.barath.common.dto.StudentCountResponse
import com.barath.common.dto.YearCountDTO
import com.barath.common.exception.NotAStudentException
import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ResourceNotFoundException
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.data.entity.AdminAuditLog
import com.barath.gceshostelserver.data.entity.StaffEntity
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.repository.AdminAuditLogRepository
import com.barath.gceshostelserver.service.FCMService
import com.barath.gceshostelserver.repository.StudentRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.getOrThrow
import org.springframework.data.domain.PageRequest
import org.springframework.security.crypto.password.PasswordEncoder
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class StudentManagementService(
    private val userRepository: UserRepository,
    private val passwordEncoder: PasswordEncoder,
    private val fcmService: FCMService,
    private val studentRepository: StudentRepository,
    private val auditLogRepository: AdminAuditLogRepository
) {
    private val log = LoggerFactory.getLogger(StudentManagementService::class.java)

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
        } else if (head is StaffEntity) {
            targetGender = if (role == "STAFF_WARDEN") head.gender else null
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
            pageable = PageRequest.of(page, size)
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
            if (role == "STAFF_ADMIN") throw ValidationException("Staff must use 'Add Single Student' to provide full details")
            Triple("Unknown", 1, "MALE")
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

        val students = toCreate.map { id ->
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
        }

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
            log.warn("Failed to send logout notification to {}: {}", regno, e.message)
        }

        userRepository.delete(student)
        return "Student $regno removed successfully"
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
        } else if (head is StaffEntity) {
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
                registerNumber = student.registerNumber,
                email = student.email
            )
        }

        return ManagedStudentsResponse(
            students = dtos,
            classInfo = "Search Results: '${query}' (${dtos.size})"
        )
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
            targetGender = "MALE"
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
        } else if (head is StaffEntity) {
            targetGender = if (role == "STAFF_WARDEN") head.gender ?: "MALE" else "MALE"
            targetDept = dept
        } else {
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
                log.warn("Failed to send bulk logout notifications: {}", e.message)
            }
        }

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
}
