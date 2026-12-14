package com.barath.gceshostelserver.service

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ResponsibilityGapServiceTest {
    private fun h(app: String, role: String, gender: String? = null, year: Int? = null, dept: String? = null) = listOf(app, role, gender, year, dept)
    private fun g(gender: String, year: Int, dept: String, n: Int) = listOf<Any?>(gender, year, dept, n)

    @Test
    fun `lists each hostel and year without a deputy warden, and roles nobody holds`() {
        val holders = listOf(
            h("MESS_REDUCTION", "DEPUTY_WARDEN", "MALE", 1), h("MESS_REDUCTION", "WARDEN", year = 0),
            h("OUTPASS", "FACULTY_ADVISOR", year = 1, dept = "CSE"), h("OUTPASS", "WARDEN", year = 1)
        )
        val groups = listOf(g("MALE", 1, "CSE", 10), g("MALE", 3, "CSE", 4), g("FEMALE", 1, "ECE", 2))
        val gaps = ResponsibilityGapService.compute(holders, groups)
        val dw = gaps.filter { it.role == "DEPUTY_WARDEN" }.map { it.scope }
        assertEquals(listOf("Girls hostel, Year 1", "Boys hostel, Year 3"), dw)
        assertTrue(gaps.none { it.app == "MESS_REDUCTION" && it.role == "WARDEN" }, "a warden for all years covers every year")
        assertTrue(gaps.any { it.app == "MESS_REDUCTION" && it.role == "OFFICE" })
        assertEquals(setOf("CSE, Year 3", "ECE, Year 1"), gaps.filter { it.role == "FACULTY_ADVISOR" }.map { it.scope }.toSet())
        assertTrue(gaps.any { it.app == "OUTPASS" && it.role == "CONTROLLER" })
        assertTrue(gaps.none { it.app == "OUTPASS" && it.role == "WARDEN" })
    }

    @Test
    fun `responsibilities are described in words`() {
        assertEquals("Mess Reduction Deputy Warden (Boys hostel, Year 2)", ResponsibilityGapService.describe("MESS_REDUCTION", "DEPUTY_WARDEN", "MALE", 2, null))
        assertEquals("Outpass Faculty Advisor (CSE, Year 1)", ResponsibilityGapService.describe("OUTPASS", "FACULTY_ADVISOR", null, 1, "CSE"))
        assertEquals("Mess Reduction Warden (All years)", ResponsibilityGapService.describe("MESS_REDUCTION", "WARDEN", null, 0, null))
        assertEquals("Outpass Parent Call Controller", ResponsibilityGapService.describe("OUTPASS", "CONTROLLER", null, null, null))
    }
}
