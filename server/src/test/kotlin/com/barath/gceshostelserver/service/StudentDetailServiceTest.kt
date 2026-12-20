package com.barath.gceshostelserver.service

import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.data.entity.StaffEntity
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.repository.AdminAuditLogRepository
import com.barath.gceshostelserver.repository.StudentDailyStatusRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.WeeklyDietPlanRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import java.util.Optional

/** Office edits of a student: the edit form always sends the student's own register number back. */
class StudentDetailServiceTest {

    private val users = mock(UserRepository::class.java)
    private val encoder = org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(4)
    private val service = StudentDetailService(
        users,
        mock(StudentDailyStatusRepository::class.java),
        mock(WeeklyDietPlanRepository::class.java),
        mock(AdminAuditLogRepository::class.java), encoder
    )
    private val office = StaffEntity("OFF001", "Office", "x", "STAFF_ADMIN")

    private fun student(id: String, reg: Long) =
        StudentEntity(id, "Student $reg", "x", "ECE", 2, "MALE", admin_level = "NONE").apply { rollNumber = reg }

    @Test
    fun `temporary number update preserves student identity`() {
        assertEquals(15L, StudentManagementService.admissionNumber("15"))
        val firstYear = student("s1", StudentManagementService.admissionNumber("87654321"))
        `when`(users.findById("s1")).thenReturn(Optional.of(firstYear))
        service.updateStudentDetails("OFF001", "s1", newRegisterNumber = "830101106001")
        assertEquals("s1", firstYear.id)
        assertEquals(830101106001L, firstYear.rollNumber)
    }

    @Test
    fun `rotate only the original first login password and preserve zeros`() {
        val s = student("s2", 1234).apply {
            isProfileComplete = false
            studentNumber = "001234"
            password = encoder.encode("001234")
        }
        `when`(users.findById("s2")).thenReturn(Optional.of(s))
        service.updateStudentDetails("OFF001", "s2", newRegisterNumber = "00076543")
        assertEquals("00076543", s.displayNumber)
        assertEquals(true, encoder.matches("00076543", s.password))
        val personal = encoder.encode("personal-password")
        s.password = personal
        service.updateStudentDetails("OFF001", "s2", newRegisterNumber = "830101106001")
        assertEquals(personal, s.password)
        s.isProfileComplete = true
        val changed = encoder.encode("830101106001")
        s.password = changed
        service.updateStudentDetails("OFF001", "s2", newRegisterNumber = "830101106002")
        assertEquals(changed, s.password)
    }

    @Test
    fun `admission type comes from office selection`() {
        assertEquals("STANDARD", StudentManagementService.admissionType("NEW"))
        assertEquals("TRANSFER", StudentManagementService.admissionType("TRANSFER"))
        assertEquals("LATERAL", StudentManagementService.admissionType("LATERAL"))
    }

    init {
        `when`(users.findById("OFF001")).thenReturn(Optional.of(office))
    }

    @Test
    fun `saving the student's own register number with other changes works`() {
        val ravi = student("s1", 830101106001)
        `when`(users.findById("s1")).thenReturn(Optional.of(ravi))
        `when`(users.findByRollNumber(830101106001)).thenReturn(ravi)

        service.updateStudentDetails("OFF001", "s1", newYear = 3, newRegisterNumber = "830101106001")

        assertEquals(3, ravi.year)
        assertEquals(830101106001, ravi.rollNumber)
    }

    @Test
    fun `another student's register number is still refused`() {
        val ravi = student("s1", 830101106001)
        val kumar = student("s2", 830101106002)
        `when`(users.findById("s1")).thenReturn(Optional.of(ravi))
        `when`(users.findByRollNumber(830101106002)).thenReturn(kumar)

        val e = assertThrows<ValidationException> {
            service.updateStudentDetails("OFF001", "s1", newRegisterNumber = "830101106002")
        }
        assertEquals("Register number 830101106002 is already assigned to another student", e.message)
        assertEquals(830101106001, ravi.rollNumber)
    }
}
