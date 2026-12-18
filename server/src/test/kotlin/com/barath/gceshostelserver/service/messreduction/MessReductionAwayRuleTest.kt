package com.barath.gceshostelserver.service.messreduction

import com.barath.gceshostelserver.service.messreduction.MessReductionAwayService.AwayPeriod
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** The away and lock days of an approved reduction (leaving day and arrival day are in the hostel). */
class MessReductionAwayRuleTest {

    private fun d(day: Int) = LocalDate.of(2026, 12, day)

    @Test
    fun `leave 10 arrive 15 - away 11 to 14, locked 10 to 14, back on 15`() {
        val p = AwayPeriod(1, "u", d(10), d(15), null)
        assertEquals((11..14).map(::d), (8..17).map(::d).filter { p.awayOn(it) })
        assertEquals((10..14).map(::d), (8..17).map(::d).filter { p.lockedOn(it) })
        assertEquals(d(15), p.backOn)
    }

    @Test
    fun `a to date before the day before arrival ends the away days`() {
        val p = AwayPeriod(1, "u", d(10), d(20), d(12))
        assertEquals(listOf(d(11), d(12)), (8..22).map(::d).filter { p.awayOn(it) })
        assertEquals(d(13), p.backOn)
        assertFalse(p.lockedOn(d(13)))
    }

    @Test
    fun `back the next day - only the leaving day is locked and no day is away`() {
        val p = AwayPeriod(1, "u", d(10), d(11), null)
        assertTrue((8..12).map(::d).none { p.awayOn(it) })
        assertEquals(listOf(d(10)), (8..12).map(::d).filter { p.lockedOn(it) })
        assertEquals(d(11), p.backOn)
    }
}
