package com.barath.gceshostel

import com.barath.common.data.AdminLevel
import com.barath.common.data.canChangeStudentRole
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudentRoleAssignmentTest {

    private fun can(
        actor: AdminLevel,
        actorDept: String? = "CSE",
        actorYear: Int? = 2,
        actorGender: String? = "MALE",
        targetCurrent: AdminLevel = AdminLevel.NONE,
        targetDept: String? = "CSE",
        targetYear: Int? = 2,
        targetGender: String? = "MALE",
        newRole: AdminLevel
    ) = canChangeStudentRole(actor, actorDept, actorYear, actorGender, targetCurrent, targetDept, targetYear, targetGender, newRole)

    @Test
    fun headManagesHeadDeptAndNormalInOwnHostelOnly() {
        assertTrue(can(AdminLevel.HEAD, newRole = AdminLevel.HEAD_DEPT, targetDept = "ECE", targetYear = 4))
        assertTrue(can(AdminLevel.HEAD, newRole = AdminLevel.NORMAL))
        assertTrue(can(AdminLevel.HEAD, targetCurrent = AdminLevel.HEAD_DEPT, newRole = AdminLevel.NONE))
        assertFalse(can(AdminLevel.HEAD, newRole = AdminLevel.NORMAL, targetGender = "FEMALE"))
        assertFalse(can(AdminLevel.HEAD, newRole = AdminLevel.HEAD))
        assertFalse(can(AdminLevel.HEAD, newRole = AdminLevel.DEV_ADMIN))
        assertFalse(can(AdminLevel.HEAD, targetCurrent = AdminLevel.HEAD, newRole = AdminLevel.NONE))
        assertFalse(can(AdminLevel.HEAD, targetCurrent = AdminLevel.DEV_ADMIN, newRole = AdminLevel.NONE))
    }

    @Test
    fun headDeptManagesNormalInOwnClassOnly() {
        assertTrue(can(AdminLevel.HEAD_DEPT, newRole = AdminLevel.NORMAL))
        assertTrue(can(AdminLevel.HEAD_DEPT, targetCurrent = AdminLevel.NORMAL, newRole = AdminLevel.NONE))
        assertFalse(can(AdminLevel.HEAD_DEPT, newRole = AdminLevel.NORMAL, targetDept = "ECE"))
        assertFalse(can(AdminLevel.HEAD_DEPT, newRole = AdminLevel.NORMAL, targetYear = 3))
        assertFalse(can(AdminLevel.HEAD_DEPT, newRole = AdminLevel.NORMAL, targetGender = "FEMALE"))
        assertFalse(can(AdminLevel.HEAD_DEPT, newRole = AdminLevel.HEAD_DEPT))
        assertFalse(can(AdminLevel.HEAD_DEPT, newRole = AdminLevel.HEAD))
        assertFalse(can(AdminLevel.HEAD_DEPT, targetCurrent = AdminLevel.HEAD_DEPT, newRole = AdminLevel.NORMAL))
        assertFalse(can(AdminLevel.HEAD_DEPT, targetCurrent = AdminLevel.HEAD, newRole = AdminLevel.NONE))
    }

    @Test
    fun devAdminUnscopedAndOthersDenied() {
        assertTrue(can(AdminLevel.DEV_ADMIN, newRole = AdminLevel.HEAD, targetGender = "FEMALE", targetDept = "ECE", targetYear = 4))
        assertTrue(can(AdminLevel.DEV_ADMIN, newRole = AdminLevel.DEV_ADMIN))
        assertFalse(can(AdminLevel.NORMAL, newRole = AdminLevel.NORMAL))
        assertFalse(can(AdminLevel.NONE, newRole = AdminLevel.NORMAL))
    }
}
