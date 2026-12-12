package com.barath.gceshostelserver.service

import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.data.entity.AdminAuditLog
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.repository.AdminAuditLogRepository
import com.barath.gceshostelserver.service.FCMService
import com.barath.gceshostelserver.repository.StudentRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.getOrThrow
import jakarta.persistence.EntityManager
import jakarta.persistence.LockModeType
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class PromotionService(
    private val userRepository: UserRepository,
    private val studentRepository: StudentRepository,
    private val fcmService: FCMService,
    private val auditLogRepository: AdminAuditLogRepository,
    private val entityManager: EntityManager,
    private val afterCommitExecutor: com.barath.gceshostelserver.util.AfterCommitExecutor,
    private val roomRecordService: com.barath.gceshostelserver.service.rooms.RoomRecordService,
    private val notificationCentre: com.barath.gceshostelserver.service.notifications.NotificationCentreService,
    private val lifecycle: com.barath.gceshostelserver.service.lifecycle.StudentLifecycleService
) {
    private val log = LoggerFactory.getLogger(PromotionService::class.java)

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
            if (head !is StudentEntity) throw PermissionDeniedException("Invalid state")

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

        // The promoted students give their room for the new year again.
        val hostels = hostelsOf(studentsToPromoteIds)
        queueRoomNotices(headId, roomRecordService.onPromotion(headId, hostels, studentsToPromoteIds, hostelWide = false, label = null))

        val tokens = studentRepository.findTokensByUserIds(studentsToPromoteIds)
        if (tokens.isNotEmpty()) {
            afterCommitExecutor.execute {
                fcmService.sendMulticastNotification(
                    tokens = tokens,
                    title = "Congratulation you have been promoted",
                    body = "You have been promoted to Year $toYear. Please reload or wait for auto-update.",
                    data = mapOf(
                        "action" to "PROMOTION",
                        "newYear" to toYear.toString()
                    )
                )
            }
        }

        val scopeMsg = targetDept ?: "All Departments"
        return "Promoted $promotedCount students from Year $fromYear to Year $toYear ($scopeMsg)"
    }

    @Transactional
    fun deleteFinalYearStudents(headId: String, dept: String? = null, confirmation: String, lastDay: String? = null): String {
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

        val tokenRows = userRepository.findFcmTokensByIds(studentIds)
        val logoutTokens = tokenRows.mapNotNull { row ->
            val token = row[1] as? String
            token?.takeIf { it.isNotBlank() }
        }
        if (logoutTokens.isNotEmpty()) {
            afterCommitExecutor.execute {
                try {
                    fcmService.sendMulticastNotification(
                        tokens = logoutTokens,
                        title = "Account Removed",
                        body = "Graduated - Account removed by admin",
                        data = mapOf(
                            "action" to "FORCE_LOGOUT",
                            "reason" to "Graduated - Account removed by admin"
                        )
                    )
                } catch (e: Exception) {
                    log.warn("Failed to send logout notification: {}", e.message)
                }
            }
        }

        // Graduates leave the hostel: their stays are closed (reason "completed the course") with the
        // last day given, or a departure the office planned for them. Without either, the last day is
        // left for the office to record before billing; it is never guessed.
        lifecycle.recordExits(
            headId, studentIds,
            com.barath.gceshostelserver.service.lifecycle.ExitDetails(exitReason = "GRADUATED", lastDay = lastDay?.takeIf { it.isNotBlank() }),
            com.barath.gceshostelserver.service.lifecycle.ExitVia.FINAL_YEAR_DELETE
        )
        userRepository.bulkDeleteActiveTokens(studentIds)
        userRepository.bulkDeletePermanentSubscriptions(studentIds)
        userRepository.bulkDeleteDietPlans(studentIds)
        userRepository.bulkDeleteDailyStatus(studentIds)
        userRepository.bulkDeleteStudentRecords(studentIds)
        val deletedUsers = userRepository.bulkDeleteUserRecords(studentIds)

        val deptDesc = dept ?: "All Departments"
        auditLogRepository.save(
            AdminAuditLog(
                actorId = headId,
                targetId = null,
                actionType = "FINAL_YEAR_DELETE",
                previousValue = "Graduated (Year 4 removed): ${studentIds.joinToString(",")}",
                newValue = "Count: $deletedUsers ($deptDesc" + (targetGender?.let { ", $it" } ?: "") + (lastDay?.takeIf { it.isNotBlank() }?.let { ", last day $it" } ?: "") + ")",
                ipAddress = null
            )
        )
        return "Deleted $deletedUsers final year students ($deptDesc)"
    }

    @Transactional
    fun cascadePromotion(headId: String, dept: String? = null, confirmation: String, academicYear: String? = null, lastDay: String? = null): String {
        val head = userRepository.getOrThrow(headId, "User")
        val role = head.role ?: "NONE"

        if (role != "HEAD" && role != "STAFF_ADMIN" && role != "DEV_ADMIN") {
            throw PermissionDeniedException("Only HEAD can perform cascade promotion")
        }

        if (confirmation != "DELETE YEAR 4") {
            throw ValidationException("Incorrect confirmation text. Please type 'DELETE YEAR 4'")
        }

        val targetGender = if (head is StudentEntity && role != "DEV_ADMIN") head.gender else null

        // A whole-hostel promotion starts a new academic period; refuse to repeat one.
        if (dept == null) {
            roomRecordService.assertPromotionAllowed(
                if (targetGender != null) setOfNotNull(com.barath.gceshostelserver.service.billing.Hostel.ofGender(targetGender))
                else com.barath.gceshostelserver.service.billing.Hostel.entries.toSet(),
                academicYear
            )
        }

        val year4Ids = studentRepository.findStudentIdsForBulkDelete(
            gender = targetGender,
            dept = dept,
            year = 4
        )

        if (year4Ids.isNotEmpty()) {
            val tokenRows = userRepository.findFcmTokensByIds(year4Ids)
            val logoutTokens = tokenRows.mapNotNull { row ->
                val token = row[1] as? String
                token?.takeIf { it.isNotBlank() }
            }
            if (logoutTokens.isNotEmpty()) {
                afterCommitExecutor.execute {
                    try {
                        fcmService.sendMulticastNotification(
                            tokens = logoutTokens,
                            title = "Account Removed",
                            body = "Graduated - Account removed by admin",
                            data = mapOf(
                                "action" to "FORCE_LOGOUT",
                                "reason" to "Graduated - Account removed by admin"
                            )
                        )
                    } catch (e: Exception) {
                        log.warn("Failed to send logout notification: {}", e.message)
                    }
                }
            }

            lifecycle.recordExits(
                headId, year4Ids,
                com.barath.gceshostelserver.service.lifecycle.ExitDetails(exitReason = "GRADUATED", lastDay = lastDay?.takeIf { it.isNotBlank() }),
                com.barath.gceshostelserver.service.lifecycle.ExitVia.CASCADE_PROMOTION
            )
            userRepository.bulkDeleteActiveTokens(year4Ids)
            userRepository.bulkDeletePermanentSubscriptions(year4Ids)
            userRepository.bulkDeleteDietPlans(year4Ids)
            userRepository.bulkDeleteDailyStatus(year4Ids)
            userRepository.bulkDeleteStudentRecords(year4Ids)
            userRepository.bulkDeleteUserRecords(year4Ids)
        }
        val deletedCount = year4Ids.size

        // Who is promoted, read before the years change. Graduates are not included: their
        // room records and bills stay as history (student_room_records has no foreign key).
        val promotedIds = (1..3).flatMap { y ->
            if (targetGender != null) {
                if (dept != null) studentRepository.findStudentIdsForPromotionByDept(y, targetGender, dept)
                else studentRepository.findStudentIdsForPromotionGlobal(y, targetGender)
            } else {
                if (dept != null) studentRepository.findStudentIdsForPromotionByDept(y, dept)
                else studentRepository.findStudentIdsForPromotionGlobal(y)
            }
        }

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

        auditLogRepository.save(
            AdminAuditLog(
                actorId = headId,
                targetId = null,
                actionType = "CASCADE_PROMOTE",
                previousValue = "Graduated (Year 4 removed): ${year4Ids.joinToString(",")}",
                newValue = "Promoted ${promotedIds.size}: Y3->Y4 $p3, Y2->Y3 $p2, Y1->Y2 $p1 (" + (dept ?: "all departments") + (targetGender?.let { ", $it" } ?: "") + ")",
                ipAddress = null
            )
        )

        // A promotion of a whole hostel starts its new academic period; a department-only
        // promotion asks just the promoted students for their room again.
        val hostels: Set<com.barath.gceshostelserver.service.billing.Hostel> =
            if (targetGender != null) setOfNotNull(com.barath.gceshostelserver.service.billing.Hostel.ofGender(targetGender))
            else com.barath.gceshostelserver.service.billing.Hostel.entries.toSet()
        queueRoomNotices(
            headId,
            roomRecordService.onPromotion(headId, hostels, promotedIds, hostelWide = dept == null, label = academicYear)
        )

        val deptDesc = dept ?: "All Departments"
        return "Cascade Complete ($deptDesc): Deleted $deletedCount Year 4s. Promoted: Y3->Y4 ($p3), Y2->Y3 ($p2), Y1->Y2 ($p1)"
    }

    private fun hostelsOf(ids: List<String>): Set<com.barath.gceshostelserver.service.billing.Hostel> =
        studentRepository.findAllById(ids).mapNotNull { com.barath.gceshostelserver.service.billing.Hostel.ofGender(it.gender) }.toSet()

    /** Room notices go out only after the promotion has committed. */
    private fun queueRoomNotices(actorId: String, notices: List<com.barath.gceshostelserver.service.rooms.RoomNotice>) {
        if (notices.isEmpty()) return
        afterCommitExecutor.execute {
            notices.forEach { notice ->
                try {
                    notificationCentre.sendRoomNotice(actorId, notice)
                } catch (e: Exception) {
                    log.warn("Room update notice {} failed: {}", notice.dedupeKey, e.message)
                }
            }
        }
    }
}
