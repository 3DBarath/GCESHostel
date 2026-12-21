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
import com.barath.gceshostelserver.repository.DepartmentRepository
import com.barath.gceshostelserver.repository.StudentRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.getOrThrow
import org.springframework.data.domain.PageRequest
import org.springframework.security.crypto.password.PasswordEncoder
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
import kotlin.jvm.JvmStatic
import kotlin.jvm.JvmOverloads

@Service
class StudentManagementService(
    private val userRepository: UserRepository,
    private val passwordEncoder: PasswordEncoder,
    private val fcmService: FCMService,
    private val studentRepository: StudentRepository,
    private val auditLogRepository: AdminAuditLogRepository,
    private val departmentRepository: DepartmentRepository,
    private val lifecycle: com.barath.gceshostelserver.service.lifecycle.StudentLifecycleService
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

        if (role !in listOf("HEAD", "HEAD_DEPT", "DEV_ADMIN") && role != "STAFF_ADMIN") {
            throw PermissionDeniedException("Insufficient permissions to view managed students")
        }

        val studentEntity = studentRepository.findById(headId).orElse(null)
        val staffEntity = if (studentEntity == null) userRepository.findById(headId).orElse(null) as? StaffEntity else null

        val targetDept: String?
        val targetYear: Int?
        val targetGender: String?

        if (role == "DEV_ADMIN") {
            targetGender = null
            targetDept = filterDept
            targetYear = filterYear
        } else if (studentEntity != null) {
            targetGender = studentEntity.gender
            if (role == "HEAD" && scope != "class") {
                targetDept = filterDept
                targetYear = filterYear
            } else {
                targetDept = studentEntity.dept
                targetYear = studentEntity.year
            }
        } else if (staffEntity != null) {
            targetGender = if (role == "STAFF_WARDEN") staffEntity.gender else null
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
            studentEntity != null -> "${studentEntity.dept} - Year ${studentEntity.year} - ${studentEntity.gender}${filterRole?.let { " - $it" } ?: ""}"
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
    @JvmOverloads
    fun addSkeletonStudent(
        headId: String,
        regno: String,
        admission: com.barath.gceshostelserver.service.lifecycle.AdmissionDetails? = null
    ): String {
        val head = userRepository.getOrThrow(headId, "User")
        val role = head.role ?: "NONE"

        com.barath.gceshostelserver.security.AccessPolicy.requireOffice(head, "add students")

        val (dept, year, gender) = if (head is StudentEntity) {
            Triple(head.dept, head.year, head.gender)
        } else {
            if (role == "STAFF_ADMIN") throw ValidationException("Staff must use 'Add Single Student' to provide full details")
            Triple("Unknown", 1, "MALE")
        }

        if (regno.isBlank()) {
            throw ValidationException("Registration number cannot be empty")
        }

        val number = regno.trim()
        val registerNo = admissionNumber(number)

        if (userRepository.findByRollNumber(registerNo) != null) {
            throw ValidationException("Student with register number $number already exists")
        }

        val studentId = UUID.randomUUID().toString()

        val skeletonStudent = StudentEntity(
            id = studentId,
            name = "Student $number",
            password = passwordEncoder.encode(number),
            dept = dept,
            year = year,
            gender = gender,
            admin_level = "NONE",
            isProfileComplete = false,
            studentType = admissionType(admission?.admissionCategory)
        ).also { it.rollNumber = registerNo; it.studentNumber = number }

        userRepository.save(skeletonStudent)
        lifecycle.admit(headId, listOf(skeletonStudent), admission)
        return "Student $number added successfully. Default password: $number"
    }

    @Transactional
    @JvmOverloads
    fun addSingleStudent(
        headId: String,
        regno: String,
        dept: String,
        year: Int,
        gender: String,
        admission: com.barath.gceshostelserver.service.lifecycle.AdmissionDetails? = null
    ): String {
        val head = userRepository.getOrThrow(headId, "User")
        val role = head.role ?: "NONE"

        com.barath.gceshostelserver.security.AccessPolicy.requireOffice(head, "add students")

        if (head is StudentEntity && role != "DEV_ADMIN") {
            if (gender != head.gender) {
                throw ValidationException("Cannot add student to a different gender block")
            }
        }

        if (regno.isBlank()) {
            throw ValidationException("Registration number cannot be empty")
        }

        val number = regno.trim()
        val registerNo = admissionNumber(number)

        if (userRepository.findByRollNumber(registerNo) != null) {
            throw ValidationException("Student with register number $number already exists")
        }

        val studentId = UUID.randomUUID().toString()

        val student = StudentEntity(
            id = studentId,
            name = "Student $number",
            password = passwordEncoder.encode(number),
            dept = dept,
            year = year,
            gender = gender,
            admin_level = "NONE",
            isProfileComplete = false,
            studentType = admissionType(admission?.admissionCategory)
        ).also { it.rollNumber = registerNo; it.studentNumber = number }

        userRepository.save(student)
        lifecycle.admit(headId, listOf(student), admission)
        return "Student $number added successfully"
    }

    @Transactional
    @JvmOverloads
    fun addBundleStudents(
        headId: String,
        startRegNo: String,
        endRegNo: String,
        dept: String,
        year: Int,
        gender: String,
        excludeRegNos: List<String> = emptyList(),
        admission: com.barath.gceshostelserver.service.lifecycle.AdmissionDetails? = null
    ): String {
        val head = userRepository.getOrThrow(headId, "User")
        val role = head.role ?: "NONE"
        com.barath.gceshostelserver.security.AccessPolicy.requireOffice(head, "add students")

        if (head is StudentEntity && head.gender != gender && role != "DEV_ADMIN") {
            throw PermissionDeniedException("Cannot add students to different gender block")
        }

        val startSeq = extractSequenceNumber(startRegNo) ?: throw ValidationException("Invalid start sequence")
        val endSeq = extractSequenceNumber(endRegNo) ?: throw ValidationException("Invalid end sequence")

        if (startSeq > endSeq) throw ValidationException("Invalid range: start sequence ($startSeq) cannot be greater than end sequence ($endSeq)")
        if (startSeq < 1 || endSeq > 999) throw ValidationException("Sequence must be between 1 and 999")

        val studentType = when {
            startSeq in 300..699 -> "LATERAL"
            startSeq in 700..999 -> "TRANSFER"
            else -> "STANDARD"
        }

        val toCreate = mutableListOf<StudentEntity>()
        var skipped = 0

        val isFullRegNo = startRegNo.trim().length == 12 && startRegNo.trim().toLongOrNull() != null
        val batchCode = if (isFullRegNo) {
            startRegNo.trim().substring(4, 6)
        } else {
            (year % 100).toString().padStart(2, '0')
        }
        val deptCode = if (isFullRegNo) {
            startRegNo.trim().substring(6, 9)
        } else {
            resolveDeptCode(dept, departmentRepository)
        }

        for (seq in startSeq..endSeq) {
            val seqStr = seq.toString().padStart(3, '0')
            val registerNoStr = "$COLLEGE_CODE$batchCode$deptCode$seqStr"
            val registerNo = registerNoStr.toLong()

            if (excludeRegNos.any { ex ->
                val cleanEx = ex.trim()
                cleanEx.equals(registerNoStr, ignoreCase = true) ||
                cleanEx == seq.toString() ||
                cleanEx == seqStr ||
                cleanEx.equals(registerNo.toString(), ignoreCase = true) ||
                (cleanEx.length == 12 && cleanEx.endsWith(seqStr))
            }) {
                skipped++
                continue
            }

            if (userRepository.findByRollNumber(registerNo) != null) {
                skipped++
                continue
            }

            val studentId = UUID.randomUUID().toString()

            val student = StudentEntity(
                id = studentId,
                name = "Student $registerNo",
                password = passwordEncoder.encode(registerNo.toString()),
                dept = dept,
                year = year,
                gender = gender,
                admin_level = "NONE",
                isProfileComplete = false,
                studentType = admission?.admissionCategory?.let { admissionType(it) } ?: StudentEntity.detectStudentType(registerNo)
            ).also { it.rollNumber = registerNo }

            toCreate.add(student)
        }

        userRepository.saveAll(toCreate)
        lifecycle.admit(headId, toCreate, admission)
        return "Added ${toCreate.size} students, skipped $skipped"
    }

    @Transactional
    @JvmOverloads
    fun removeStudent(
        headId: String,
        regno: String,
        exit: com.barath.gceshostelserver.service.lifecycle.ExitDetails? = null,
        via: com.barath.gceshostelserver.service.lifecycle.ExitVia = com.barath.gceshostelserver.service.lifecycle.ExitVia.APP
    ): String {
        val head = userRepository.getOrThrow(headId, "User")
        val role = head.role ?: "NONE"

        com.barath.gceshostelserver.security.AccessPolicy.requireOffice(head, "remove students")

        val student = userRepository.findByIdentifier(regno) ?: throw ResourceNotFoundException("Student", regno)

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

        if (student.admin_level == "DEV_ADMIN" || student.admin_level == "HEAD") {
            throw PermissionDeniedException("Cannot remove users with HEAD or DEV_ADMIN privileges")
        }

        val displayIdentifier = student.displayNumber ?: student.name
        // The hostel stay is closed first and keeps who the student was, so their
        // final mess bill, token history and room records stay linked to them.
        lifecycle.recordExits(headId, listOf(student.id), exit, via)
        userRepository.deleteStudentCascade(student.id)

        // Tell the student only once the removal has been committed: a refused or
        // rolled-back removal must not log them out or say their account is gone.
        // The device token is read now: after the commit the account row no longer exists,
        // so a send by user id could not find the phone (the notice and sign-out were lost).
        val token = student.fcmToken?.takeIf { it.isNotBlank() }
        if (token != null) {
            afterCommit {
                try {
                    fcmService.sendMulticastNotification(
                        tokens = listOf(token),
                        title = "Account Removed",
                        body = "Your hostel account has been removed by the hostel office.",
                        data = mapOf("action" to "FORCE_LOGOUT", "reason" to "Account deleted by admin")
                    )
                } catch (e: Exception) {
                    log.warn("Failed to send logout notification to {}: {}", regno, e.message)
                }
            }
        }
        return "Student $displayIdentifier removed successfully"
    }

    @Transactional
    fun planDeparture(headId: String, regno: String, request: com.barath.gceshostelserver.service.lifecycle.PlannedDepartureRequest) =
        lifecycle.planDeparture(headId, regno, request)

    @Transactional
    fun cancelPlannedDeparture(headId: String, regno: String, reason: String?) =
        lifecycle.cancelPlannedDeparture(headId, regno, reason)

    private fun afterCommit(action: () -> Unit) {
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) {
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                object : org.springframework.transaction.support.TransactionSynchronization {
                    override fun afterCommit() = action()
                }
            )
        } else {
            action()
        }
    }

    @Transactional(readOnly = true)
    fun searchStudents(headId: String, query: String): ManagedStudentsResponse {
        val head = userRepository.getOrThrow(headId, "User")
        val role = head.role ?: "NONE"

        if (role !in listOf("HEAD", "HEAD_DEPT", "DEV_ADMIN") && role != "STAFF_ADMIN") {
            throw PermissionDeniedException("Insufficient permissions to search students")
        }

        val studentEntity = studentRepository.findById(headId).orElse(null)
        val staffEntity = if (studentEntity == null) userRepository.findById(headId).orElse(null) as? StaffEntity else null

        val targetDept: String?
        val targetYear: Int?
        val targetGender: String?

        if (role == "DEV_ADMIN") {
            targetDept = null
            targetYear = null
            targetGender = null
        } else if (studentEntity != null) {
            targetDept = if (role == "HEAD") null else studentEntity.dept
            targetYear = if (role == "HEAD") null else studentEntity.year
            targetGender = studentEntity.gender
        } else if (staffEntity != null) {
            targetDept = null
            targetYear = null
            targetGender = if (role == "STAFF_WARDEN") staffEntity.gender else null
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
                registerNumber = student.displayNumber,
                email = student.email,
                scheme75 = student.scheme75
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

        if (role !in listOf("HEAD", "HEAD_DEPT", "DEV_ADMIN") && role != "STAFF_ADMIN") {
            throw PermissionDeniedException("Insufficient permissions")
        }

        val studentEntity = studentRepository.findById(headId).orElse(null)

        // The counts cover exactly the students that promotion and final-year removal act on
        // (PromotionService): a student HEAD or class rep works on their own hostel (gender);
        // DEV_ADMIN and the office work on both hostels.
        val targetGender: String? = if (studentEntity != null && role != "DEV_ADMIN") studentEntity.gender else null
        val targetDept: String? = if (studentEntity != null && role == "HEAD_DEPT") {
            if (dept != null && dept != studentEntity.dept) {
                throw PermissionDeniedException("Cannot view counts for another department")
            }
            studentEntity.dept
        } else dept

        val results = when {
            targetDept != null && targetGender != null -> studentRepository.countByYearDeptGender(targetDept, targetGender)
            targetDept != null -> studentRepository.countByYearDept(targetDept)
            targetGender != null -> studentRepository.countByYearGender(targetGender)
            else -> studentRepository.countByYear()
        }

        val counts = results.map { row ->
            YearCountDTO(
                year = (row[0] as? Number)?.toInt() ?: 0,
                count = (row[1] as? Number)?.toInt() ?: 0
            )
        }

        val totalCount = counts.sumOf { it.count }
        val genderDesc = targetGender ?: "both hostels"
        val scope = if (targetDept != null) "$targetDept - $genderDesc" else "All Departments - $genderDesc"

        return StudentCountResponse(
            counts = counts,
            totalCount = totalCount,
            scope = scope
        )
    }

    /** Register number generation helpers */
    companion object {
        private const val COLLEGE_CODE = "8301"

        private val DEPT_CODE_MAP = mapOf(
            "CSE" to "104", "CIVIL" to "103", "MECH" to "114",
            "ECE" to "106", "EEE" to "105"
        )

        @JvmStatic
        @JvmOverloads
        fun resolveDeptCode(dept: String, departmentRepository: DepartmentRepository? = null): String {
            val clean = dept.trim().uppercase()
            if (clean.isBlank()) {
                throw ValidationException("Department cannot be empty")
            }
            DEPT_CODE_MAP[clean]?.let { return it }
            if (clean.matches(Regex("""^\d{1,3}$"""))) {
                return clean.padStart(3, '0')
            }
            if (departmentRepository != null && departmentRepository.existsById(clean)) {
                return (Math.abs(clean.hashCode()) % 700 + 200).toString().padStart(3, '0')
            }
            throw ValidationException("Unknown department: $dept")
        }

        @JvmStatic
        fun admissionType(category: String?): String = when (category?.trim()?.uppercase()) {
            "LATERAL" -> "LATERAL"
            "TRANSFER" -> "TRANSFER"
            else -> "STANDARD"
        }

        @JvmStatic
        fun admissionNumber(value: String): Long = value.trim().let { digits ->
            digits.takeIf { it.length <= 20 && it.all { c -> c in '0'..'9' } }?.toLongOrNull()?.takeIf { it > 0 }
                ?: throw ValidationException("Enter a positive application or register number within the supported integer range")
        }

        @JvmStatic
        fun extractSequenceNumber(input: String): Int? {
            val clean = input.trim()
            if (clean.length == 12 && clean.toLongOrNull() != null) {
                return clean.takeLast(3).toIntOrNull()
            }
            return clean.toIntOrNull()
        }

        @JvmStatic
        @JvmOverloads
        fun parseOrGenerateRegisterNumber(
            regno: String,
            dept: String,
            year: Int,
            departmentRepository: DepartmentRepository? = null
        ): Long {
            val clean = regno.trim()
            return when {
                clean.length == 12 && clean.toLongOrNull() != null -> clean.toLong()
                clean.toIntOrNull() != null -> {
                    val seq = clean.toInt()
                    if (seq !in 1..999) throw ValidationException("Sequence number must be between 1 and 999")
                    val batchCode = (year % 100).toString().padStart(2, '0')
                    val deptCode = resolveDeptCode(dept, departmentRepository)
                    val seqStr = seq.toString().padStart(3, '0')
                    "$COLLEGE_CODE$batchCode$deptCode$seqStr".toLong()
                }
                // Anything else is a typo (for example 11 or 13 digits). Generating a different
                // number here would create the student under a register number nobody entered.
                else -> throw ValidationException("\"$clean\" is not a register number. Enter the 12-digit register number or the 1-3 digit sequence number.")
            }
        }

        @JvmStatic
        @JvmOverloads
        fun generateRegisterNumber(
            dept: String,
            year: Int,
            studentType: String,
            departmentRepository: DepartmentRepository? = null
        ): Long {
            val batchCode = (year % 100).toString().padStart(2, '0')
            val deptCode = resolveDeptCode(dept, departmentRepository)
            val seqStart = when (studentType) {
                "LATERAL" -> 300
                "TRANSFER" -> 700
                else -> 1
            }
            // Use a reasonable default sequence for single adds
            val seq = seqStart
            val seqStr = seq.toString().padStart(3, '0')
            return "$COLLEGE_CODE$batchCode$deptCode$seqStr".toLong()
        }
    }

    @Transactional
    @JvmOverloads
    fun bulkDeleteStudents(
        headId: String,
        year: Int? = null,
        dept: String? = null,
        regnos: List<String>? = null,
        exit: com.barath.gceshostelserver.service.lifecycle.ExitDetails? = null
    ): String {
        val head = userRepository.getOrThrow(headId, "User")
        val role = head.role ?: "NONE"

        com.barath.gceshostelserver.security.AccessPolicy.requireOffice(head, "remove students")

        if (year == null && dept == null && regnos.isNullOrEmpty()) {
            throw ValidationException("Must provide either year/dept filters or specific student IDs")
        }

        val studentHead = studentRepository.findById(headId).orElse(null)
        val targetGender = if (studentHead != null && role != "DEV_ADMIN") studentHead.gender else null

        val candidateIds: List<String> = if (!regnos.isNullOrEmpty()) {
            regnos.toSet().mapNotNull { regno ->
                // The app sends account ids (lower-case UUIDs); the office sends register numbers.
                val key = regno.trim()
                val user = userRepository.findByIdentifier(key) ?: userRepository.findByIdentifier(key.uppercase())
                if (user is StudentEntity) user.id else null
            }
        } else {
            studentRepository.findStudentIdsForBulkDelete(
                gender = targetGender,
                dept = dept,
                year = year
            )
        }

        // HEAD and DEV_ADMIN students are never removed in bulk, as with single removal.
        val protectedIds = if (candidateIds.isEmpty()) emptySet() else
            studentRepository.findAllById(candidateIds)
                .filter { it.admin_level == "HEAD" || it.admin_level == "DEV_ADMIN" || it.role == "HEAD" || it.role == "DEV_ADMIN" }
                .map { it.id }.toSet()
        if (!regnos.isNullOrEmpty() && protectedIds.isNotEmpty()) {
            throw PermissionDeniedException("Cannot remove users with HEAD or DEV_ADMIN privileges")
        }
        val studentIds = candidateIds.filterNot { it in protectedIds }

        if (studentIds.isEmpty()) {
            return "No students found matching deletion criteria"
        }

        val tokenRows = userRepository.findFcmTokensByIds(studentIds)
        val tokens = tokenRows.mapNotNull { it[1] as? String }.filter { it.isNotBlank() }
        if (tokens.isNotEmpty()) {
            // Only once the removal is committed (see removeStudent).
            afterCommit {
                try {
                    fcmService.sendMulticastNotification(
                        tokens = tokens,
                        title = "Account Removed",
                        body = "Your hostel account has been removed by the hostel office.",
                        data = mapOf(
                            "action" to "FORCE_LOGOUT",
                            "reason" to "Account deleted by admin"
                        )
                    )
                } catch (e: Exception) {
                    log.warn("Failed to send bulk logout notifications: {}", e.message)
                }
            }
        }

        lifecycle.recordExits(headId, studentIds, exit, com.barath.gceshostelserver.service.lifecycle.ExitVia.BULK_DELETE)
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
