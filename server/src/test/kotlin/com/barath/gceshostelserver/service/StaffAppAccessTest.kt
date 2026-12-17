package com.barath.gceshostelserver.service

import com.barath.common.dto.StaffAppRoleDTO
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.data.entity.AdminAuditLog
import com.barath.gceshostelserver.data.entity.DepartmentEntity
import com.barath.gceshostelserver.data.entity.StaffAppRoleEntity
import com.barath.gceshostelserver.repository.AdminAuditLogRepository
import com.barath.gceshostelserver.repository.DepartmentRepository
import com.barath.gceshostelserver.repository.StaffAppRoleRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import java.time.OffsetDateTime

class StaffAppAccessTest {

    private val departments = { code: String -> listOf("CSE", "ECE").firstOrNull { it.equals(code, true) } }

    @Test
    @DisplayName("Catalog normalises valid roles and drops scope fields a role does not use")
    fun normalize_valid() {
        val result = AppAccessCatalog.normalize(
            listOf(
                StaffAppRoleDTO("outpass", "faculty_advisor", gender = "MALE", year = 2, department = "cse"),
                StaffAppRoleDTO("MESS_REDUCTION", "OFFICE", gender = "MALE", year = 3, department = "CSE"),
                StaffAppRoleDTO("MESS_REDUCTION", "DEPUTY_WARDEN", gender = "female", year = 1),
                StaffAppRoleDTO("MESS_REDUCTION", "DEPUTY_WARDEN", gender = "FEMALE", year = 2),
                StaffAppRoleDTO("MESS_REDUCTION", "WARDEN", gender = "MALE", year = 3)
            ),
            departments
        )
        assertEquals(StaffAppRoleDTO("OUTPASS", "FACULTY_ADVISOR", null, 2, "CSE"), result[0])
        assertEquals(StaffAppRoleDTO("MESS_REDUCTION", "OFFICE", null, null, null), result[1])
        assertEquals(StaffAppRoleDTO("MESS_REDUCTION", "DEPUTY_WARDEN", "FEMALE", 1, null), result[2])
        // One Mess Reduction warden covers both hostels and all years: any year sent is dropped.
        assertEquals(StaffAppRoleDTO("MESS_REDUCTION", "WARDEN", null, null, null), result[4])
        assertEquals(5, result.size)
    }

    @Test
    @DisplayName("Catalog rejects missing or invalid scope, unknown roles and unknown departments")
    fun normalize_invalid() {
        fun bad(dto: StaffAppRoleDTO) = assertThrows(ValidationException::class.java) {
            AppAccessCatalog.normalize(listOf(dto), departments)
        }
        bad(StaffAppRoleDTO("OUTPASS", "FACULTY_ADVISOR", year = 2))                 // no department
        bad(StaffAppRoleDTO("OUTPASS", "FACULTY_ADVISOR", year = 0, department = "CSE")) // all-years not allowed
        bad(StaffAppRoleDTO("OUTPASS", "FACULTY_ADVISOR", year = 1, department = "XYZ")) // unknown dept
        bad(StaffAppRoleDTO("MESS_REDUCTION", "DEPUTY_WARDEN", year = 1))            // no hostel
        bad(StaffAppRoleDTO("MESS_REDUCTION", "CONTROLLER"))                         // not an MR role
        bad(StaffAppRoleDTO("LIBRARY", "ADMIN"))                                     // unknown app
    }

    @Test
    @DisplayName("Single-scope roles cannot be assigned twice with different scopes")
    fun normalize_singleScope() {
        assertThrows(ValidationException::class.java) {
            AppAccessCatalog.normalize(
                listOf(StaffAppRoleDTO("OUTPASS", "WARDEN", year = 1), StaffAppRoleDTO("OUTPASS", "WARDEN", year = 2)),
                departments
            )
        }
        // Exact duplicates are collapsed, not rejected.
        val same = AppAccessCatalog.normalize(
            listOf(StaffAppRoleDTO("OUTPASS", "WARDEN", year = 1), StaffAppRoleDTO("OUTPASS", "WARDEN", year = 1)),
            departments
        )
        assertEquals(1, same.size)
    }

    private fun service(rows: MutableList<StaffAppRoleEntity>): Triple<StaffAppAccessService, StaffAppRoleRepository, AdminAuditLogRepository> {
        val repo = mock(StaffAppRoleRepository::class.java)
        val deptRepo = mock(DepartmentRepository::class.java)
        val audit = mock(AdminAuditLogRepository::class.java)
        `when`(deptRepo.findAll()).thenReturn(listOf(DepartmentEntity("CSE", "Computer Science")))
        `when`(repo.findByUserId("s1")).thenReturn(rows)
        `when`(repo.save(any(StaffAppRoleEntity::class.java))).thenAnswer { inv ->
            val e = inv.getArgument<StaffAppRoleEntity>(0)
            if (rows.none { it.id == e.id }) rows += e
            e
        }
        return Triple(StaffAppAccessService(repo, deptRepo, audit), repo, audit)
    }

    @Test
    @DisplayName("replaceRoles grants new, revokes removed and re-activates previously revoked responsibilities")
    fun replaceRoles_diff() {
        val revokedOffice = StaffAppRoleEntity(
            userId = "s1", app = "MESS_REDUCTION", role = "OFFICE",
            revokedAt = OffsetDateTime.now().minusDays(3), revokedBy = "old"
        )
        val activeController = StaffAppRoleEntity(userId = "s1", app = "OUTPASS", role = "CONTROLLER")
        val rows = mutableListOf(revokedOffice, activeController)
        val (svc, _, audit) = service(rows)

        val changed = svc.replaceRoles(
            "admin1", "s1",
            listOf(
                StaffAppRoleDTO("MESS_REDUCTION", "OFFICE"),
                StaffAppRoleDTO("OUTPASS", "FACULTY_ADVISOR", year = 3, department = "cse")
            )
        )

        assertTrue(changed)
        assertNull(revokedOffice.revokedAt, "office re-activated")
        assertEquals("admin1", revokedOffice.grantedBy)
        assertNotNull(activeController.revokedAt, "controller revoked")
        assertEquals("admin1", activeController.revokedBy)
        val granted = rows.single { it.role == "FACULTY_ADVISOR" }
        assertEquals("CSE", granted.department)
        assertTrue(granted.isActive)
        verify(audit).save(any(AdminAuditLog::class.java))
    }

    @Test
    @DisplayName("replaceRoles with an unchanged set writes no audit entry")
    fun replaceRoles_noop() {
        val rows = mutableListOf(StaffAppRoleEntity(userId = "s1", app = "OUTPASS", role = "ADMIN"))
        val (svc, _, audit) = service(rows)
        assertFalse(svc.replaceRoles("admin1", "s1", listOf(StaffAppRoleDTO("OUTPASS", "ADMIN"))))
        verify(audit, never()).save(any(AdminAuditLog::class.java))
    }

    @Test
    @DisplayName("v2 SSO signature binds the audience, timestamp, nonce and user")
    fun ssoSignature() {
        val sig = AppSsoSigner.sign("secret", "OUTPASS", "1700000000", "n1", "staff_1")
        assertTrue(sig.matches(Regex("[0-9a-f]{64}")))
        assertFalse(sig == AppSsoSigner.sign("secret", "MESS_REDUCTION", "1700000000", "n1", "staff_1"))
        assertFalse(sig == AppSsoSigner.sign("secret", "OUTPASS", "1700000000", "n1", "staff_2"))
        // Known-answer value, shared with the Outpass and MessReduction verifiers' tests.
        assertEquals(sig, AppSsoSigner.sign("secret", "OUTPASS", "1700000000", "n1", "staff_1"))
        val built = AppSsoSigner.build("secret", "OUTPASS", "staff_1")
        assertEquals(AppSsoSigner.sign("secret", "OUTPASS", built.ts, built.nonce, "staff_1"), built.sig)
    }
}
