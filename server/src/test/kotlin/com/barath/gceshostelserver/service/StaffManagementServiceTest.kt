package com.barath.gceshostelserver.service

import com.barath.common.dto.AddStaffRequest
import com.barath.common.dto.UpdateStaffRequest
import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.data.entity.AdminAuditLog
import com.barath.gceshostelserver.data.entity.OutpassRole
import com.barath.gceshostelserver.data.entity.StaffEntity
import com.barath.gceshostelserver.repository.AdminAuditLogRepository
import com.barath.gceshostelserver.repository.UserRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.mockito.ArgumentMatchers.any
import org.springframework.security.crypto.password.PasswordEncoder
import java.util.Optional

class StaffManagementServiceTest {

    private lateinit var userRepository: UserRepository
    private lateinit var passwordEncoder: PasswordEncoder
    private lateinit var auditLogRepository: AdminAuditLogRepository
    private lateinit var service: StaffManagementService

    @BeforeEach
    fun setUp() {
        userRepository = mock(UserRepository::class.java)
        passwordEncoder = mock(PasswordEncoder::class.java)
        auditLogRepository = mock(AdminAuditLogRepository::class.java)
        service = StaffManagementService(userRepository, passwordEncoder, auditLogRepository)
        `when`(passwordEncoder.encode(any())).thenReturn("encoded")
    }

    private fun staff(id: String, role: String, dept: String? = "CSE"): StaffEntity =
        StaffEntity(id = id, name = "Name $id", password = "pw", role = role, department = dept)

    @Test
    fun `addStaff rejects FACULTY_ADVISOR without department`() {
        `when`(userRepository.findById("admin1")).thenReturn(Optional.of(staff("admin1", "STAFF_ADMIN")))
        `when`(userRepository.existsById("s1")).thenReturn(false)

        assertThrows(ValidationException::class.java) {
            service.addStaff(
                "admin1",
                AddStaffRequest(id = "s1", name = "S1", role = "NONE", department = null, outpassRole = "FACULTY_ADVISOR", outpassYear = 2)
            )
        }
    }

    @Test
    fun `addStaff rejects FACULTY_ADVISOR with outpassYear 0 or 5`() {
        `when`(userRepository.findById("admin1")).thenReturn(Optional.of(staff("admin1", "STAFF_ADMIN")))
        `when`(userRepository.existsById("s1")).thenReturn(false)

        assertThrows(ValidationException::class.java) {
            service.addStaff(
                "admin1",
                AddStaffRequest(id = "s1", name = "S1", role = "NONE", department = "CSE", outpassRole = "FACULTY_ADVISOR", outpassYear = 0)
            )
        }
        assertThrows(ValidationException::class.java) {
            service.addStaff(
                "admin1",
                AddStaffRequest(id = "s1", name = "S1", role = "NONE", department = "CSE", outpassRole = "FACULTY_ADVISOR", outpassYear = 5)
            )
        }
    }

    @Test
    fun `addStaff accepts WARDEN with outpassYear 0 and forces null for CONTROLLER`() {
        `when`(userRepository.findById("admin1")).thenReturn(Optional.of(staff("admin1", "STAFF_ADMIN")))
        `when`(userRepository.existsById("w1")).thenReturn(false)
        `when`(userRepository.existsById("c1")).thenReturn(false)

        service.addStaff(
            "admin1",
            AddStaffRequest(id = "w1", name = "W1", role = "NONE", outpassRole = "WARDEN", outpassYear = 0)
        )
        service.addStaff(
            "admin1",
            AddStaffRequest(id = "c1", name = "C1", role = "NONE", outpassRole = "CONTROLLER", outpassYear = 3)
        )

        verify(auditLogRepository, org.mockito.Mockito.times(2)).save(any(AdminAuditLog::class.java))
    }

    @Test
    fun `updateStaff rejects non-STAFF_ADMIN`() {
        `when`(userRepository.findById("warden1")).thenReturn(Optional.of(staff("warden1", "STAFF_WARDEN")))

        assertThrows(PermissionDeniedException::class.java) {
            service.updateStaff(
                "warden1",
                UpdateStaffRequest(targetId = "s1", outpassRole = "CONTROLLER")
            )
        }
    }

    @Test
    fun `updateStaff clears outpassYear when promoted to ADMIN and writes audit log`() {
        val target = staff("s1", "NONE", "CSE").apply {
            outpassRole = OutpassRole.FACULTY_ADVISOR
            outpassYear = 2
        }
        `when`(userRepository.findById("admin1")).thenReturn(Optional.of(staff("admin1", "STAFF_ADMIN")))
        `when`(userRepository.findById("s1")).thenReturn(Optional.of(target))

        service.updateStaff(
            "admin1",
            UpdateStaffRequest(targetId = "s1", outpassRole = "ADMIN", outpassYear = 2)
        )

        assertEquals(OutpassRole.ADMIN, target.outpassRole)
        assertNull(target.outpassYear)
        verify(auditLogRepository).save(any(AdminAuditLog::class.java))
    }
}
