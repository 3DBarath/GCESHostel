package com.barath.gceshostelserver.service.messreduction

import com.barath.gceshostelserver.service.messreduction.MessReductionAwayService.AwayPeriod
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** The away and lock days of an approved reduction (departure included, arrival excluded). */
class MessReductionAwayRuleTest {

    private fun d(day: Int) = LocalDate.of(2026, 12, day)

    @Test
    fun `leave 10 arrive 15 - away 10 to 14, locked 10 to 14, back on 15`() {
        val p = AwayPeriod(1, "u", d(10), d(15), null)
        assertEquals((10..14).map(::d), (8..17).map(::d).filter { p.awayOn(it) })
        assertEquals((10..14).map(::d), (8..17).map(::d).filter { p.lockedOn(it) })
        assertEquals(d(15), p.backOn)
    }

    @Test
    fun `financial to date does not unlock early`() {
        val p = AwayPeriod(1, "u", d(10), d(20), d(12))
        assertEquals((10..19).map(::d), (8..22).map(::d).filter { p.awayOn(it) })
        assertEquals(d(20), p.backOn)
        assertTrue(p.lockedOn(d(13)))
        assertFalse(p.lockedOn(d(20)))
    }

    @Test
    fun `back the next day - only the leaving day is locked and counted as away`() {
        val p = AwayPeriod(1, "u", d(10), d(11), null)
        assertEquals(listOf(d(10)), (8..12).map(::d).filter { p.awayOn(it) })
        assertEquals(listOf(d(10)), (8..12).map(::d).filter { p.lockedOn(it) })
        assertEquals(d(11), p.backOn)
    }
}
