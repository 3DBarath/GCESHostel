package com.barath.gceshostelserver.service

import com.barath.gceshostelserver.data.entity.StaffEntity
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.repository.AdminAuditLogRepository
import com.barath.gceshostelserver.repository.DepartmentRepository
import com.barath.gceshostelserver.repository.StudentRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.service.lifecycle.StudentLifecycleService
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.anyMap
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.springframework.security.crypto.password.PasswordEncoder
import java.util.Optional

/**
 * Removing one student tells their phone and signs it out. The account row is deleted
 * before the message goes, so the message must use the device token read beforehand.
 */
class StudentRemovalNoticeTest {

    private val users = mock(UserRepository::class.java)
    private val fcm = mock(FCMService::class.java)
    private val service = StudentManagementService(
        users, mock(PasswordEncoder::class.java), fcm, mock(StudentRepository::class.java),
        mock(AdminAuditLogRepository::class.java), mock(DepartmentRepository::class.java),
        mock(StudentLifecycleService::class.java)
    )

    @Test
    fun `the removed student's phone gets the notice and the sign-out`() {
        val office = StaffEntity("OFF001", "Office", "x", "STAFF_ADMIN")
        val student = StudentEntity("s1", "Ravi", "x", "ECE", 2, "MALE", admin_level = "NONE").apply {
            rollNumber = 830101106001
            fcmToken = "phone-token-1"
        }
        `when`(users.findById("OFF001")).thenReturn(Optional.of(office))
        `when`(users.findByIdentifier("830101106001")).thenReturn(student)

        service.removeStudent("OFF001", "830101106001")

        verify(users).deleteStudentCascade("s1")
        verify(fcm).sendMulticastNotification(
            listOf("phone-token-1"),
            "Account Removed",
            "Your hostel account has been removed by the hostel office.",
            mapOf("action" to "FORCE_LOGOUT", "reason" to "Account deleted by admin")
        )
        // Sends by user id would look the deleted account up again and fail.
        verify(fcm, never()).sendNotification(anyString(), anyString(), anyString())
        verify(fcm, never()).sendDataNotification(anyString(), anyMap())
    }
}
