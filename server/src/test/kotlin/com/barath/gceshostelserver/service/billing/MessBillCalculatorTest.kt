package com.barath.gceshostelserver.service.billing

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

class MessBillCalculatorTest {

    @Test
    fun `unmatched approved reductions prevent finalization`() {
        val result = MessBillCalculator.calculate(input().copy(unmatchedReductions = listOf("87654321")))
        assertTrue(result.issues.any { it.code == "REDUCTION_UNMATCHED" && it.severity == Severity.BLOCKING })
    }

    private val oct = YearMonth.of(2026, 10)
    private fun d(day: Int) = LocalDate.of(2026, 10, day)
    private fun bd(v: String) = BigDecimal(v)

    private fun config(
        daily: String? = "60", egg: String? = "7", chicken: String? = "45", salary: String? = "312",
        common: Set<LocalDate> = setOf(d(2), d(20), d(21))
    ) = BillConfig(
        month = oct,
        grocery = bd("1007337.11"), rice = bd("323442.72"), vegetables = bd("275248.00"), milk = bd("204380.00"),
        gas = bd("201400.00"), miscellaneous = bd("5600.00"), breadJam = bd("14392.00"), guestIncome = bd("95346.00"),
        workersSalary = bd("363595.00"),
        approvedDailyRate = daily?.let(::bd), approvedSalaryRate = salary?.let(::bd),
        commonReductionDates = common,
        tokenCharges = listOf(
            TokenCharge("Egg", bd("8460.00"), egg?.let(::bd)),
            TokenCharge("Chicken", bd("57800.00"), chicken?.let(::bd))
        )
    )

    private fun stay(from: LocalDate? = null, to: LocalDate? = null, id: Long = 1, joinMissing: Boolean = false, lastDayMissing: Boolean = false) =
        StayPeriod(id, from, to, "NEW", "New admission", if (to != null || lastDayMissing) "VACATED" else null,
            if (to != null || lastDayMissing) "Vacated the hostel" else null, joinMissing, lastDayMissing)

    private fun student(id: String, gender: String = "MALE", stays: List<StayPeriod> = listOf(stay())) =
        BillStudent(id, "8301$id", "Student $id", "CSE", 1, gender, "4007", stays)

    /** Token counts as dated tokens from the 3rd of the month onwards. */
    private fun dated(counts: Map<String, Map<String, Int>>, from: Int = 3) =
        counts.mapValues { (_, byName) -> byName.mapValues { (_, n) -> (0 until n).map { d(from + it % 25) } } }

    private fun input(
        cfg: BillConfig = config(),
        students: List<BillStudent> = listOf(student("1")),
        tokens: Map<String, Map<String, Int>> = mapOf("1" to mapOf("Egg" to 2, "Chicken" to 2)),
        reductions: List<ApprovedReduction> = emptyList(),
        adjustments: Map<String, BillAdjustment> = emptyMap(),
        menuOrder: List<String> = listOf("Egg", "Chicken"),
        tokenDates: Map<String, Map<String, List<LocalDate>>>? = null
    ) = BillInput(cfg, students, tokenDates ?: dated(tokens), reductions, adjustments, emptyList(), 0, menuOrder)

    private fun BillResult.token(name: String) = tokens.single { it.name == name }

    @Test
    fun `fixed charges match department and year without changing meal rates`() {
        val students = listOf(student("1"), student("2","FEMALE").copy(year = 2),
            student("3").copy(dept = "ECE"), student("4","FEMALE").copy(dept = "ECE", year = 2))
        val original = input(students = students, adjustments = mapOf("1" to BillAdjustment(bd("50.00"))))
        val base = MessBillCalculator.calculate(original)
        val cfg = config().copy(additionalCharges = listOf(
            AdditionalCharge("Pongal", bd("100")), AdditionalCharge("Lab", bd("20"), dept = "CSE"),
            AdditionalCharge("Maintenance", bd("10"), year = 1),
            AdditionalCharge("Event", bd("5.50"), dept = "cse", year = 1)
        ))
        val result = MessBillCalculator.calculate(input(cfg, students, adjustments = original.adjustments))
        assertEquals(base.daily, result.daily)
        assertEquals(base.salary, result.salary)
        val amounts = mapOf("1" to "135.50", "2" to "120.00", "3" to "110.00", "4" to "100.00")
        result.lines.forEach { line ->
            val before = base.lines.single { it.student.studentId == line.student.studentId }
            val charge = bd(amounts.getValue(line.student.studentId))
            assertEquals(charge, line.additionalAmount)
            assertEquals(before.currentAmount + charge, line.currentAmount)
            assertEquals(before.totalAmount + charge, line.totalAmount)
        }
    }

    @Test
    fun `reference row - 28 mess days, 2 eggs, 2 chicken and salary make 2096`() {
        val result = MessBillCalculator.calculate(input())
        val line = result.lines.single()
        assertEquals(31, line.monthDays)
        assertEquals(3, line.commonDays)
        assertEquals(0, line.reductionDays)
        assertEquals(28, line.messDays)
        assertEquals(bd("1680.00"), line.messAmount)
        assertEquals(listOf(LineToken("Egg", 2, bd("14.00")), LineToken("Chicken", 2, bd("90.00"))), line.tokens)
        assertEquals(bd("312.00"), line.salaryAmount)
        assertEquals(bd("2096.00"), line.currentAmount)
        assertEquals(bd("0.00"), line.previousDues)
        assertEquals(bd("2096.00"), line.totalAmount)
        assertFalse(result.blocking, result.issues.toString())
    }

    @Test
    fun `previous dues are added to the current bill`() {
        val result = MessBillCalculator.calculate(input(adjustments = mapOf("1" to BillAdjustment(previousDues = bd("2363")))))
        assertEquals(bd("4459.00"), result.lines.single().totalAmount)
    }

    @Test
    fun `calculated rates follow the reference sheet and suggestions round to the rupee`() {
        // 1236 students x 28 mess days, egg/chicken token totals as in the reference.
        val students = (1..1230).map { student("$it") } + (1231..1279).map { student("$it") }
        val tokens = students.associate { s ->
            val n = s.studentId.toInt()
            s.studentId to buildMap {
                if (n <= 1230) put("Egg", 1)
                put("Chicken", 1)
            }
        }
        val result = MessBillCalculator.calculate(input(students = students, tokens = tokens))
        assertEquals(1230L, result.token("Egg").rate.divisor)
        assertEquals(bd("6.8780"), result.token("Egg").rate.calculated)
        assertEquals(bd("7"), result.token("Egg").rate.suggested)
        assertEquals(1279L, result.token("Chicken").rate.divisor)
        assertEquals(bd("45.1916"), result.token("Chicken").rate.calculated)
        assertEquals(bd("45"), result.token("Chicken").rate.suggested)
        assertEquals(bd("1936453.83"), result.netExpense)
        assertEquals(1279L * 28, result.daily.divisor)
        // Egg and chicken are approved at the rounded calculation: nothing to review.
        // The daily rate (60, calculated 54.0728) and the salary rate (312, calculated 284.2807)
        // differ: both are reported for review, neither blocks.
        val differs = result.issues.filter { it.code == "RATE_DIFFERS_FROM_CALCULATED" }
        assertEquals(listOf("daily mess", "mess workers salary"), differs.map { it.message.substringAfter("approved ").substringBefore(" rate") })
        assertTrue(differs.all { it.severity == Severity.WARNING })
        assertTrue(differs[0].message.contains("54.0728"), differs[0].message)
        assertTrue(differs[1].message.contains("284.2807"), differs[1].message)
        assertFalse(result.blocking, result.issues.toString())
    }

    @Test
    fun `an approved leave crossing the month end only reduces this month's days, overlaps count once`() {
        // Leave 25 Oct, arrive 6 Nov, deduction 3: 26 Oct to 5 Nov is 11 days in between, 8 reduced:
        // 26 to 31 Oct (6, this bill) and 1, 2 Nov (the November bill).
        val spanning = ApprovedReduction(10, "1", d(25), LocalDate.of(2026, 11, 6), 3)
        // A second leave 27 Oct, arrive 31 Oct, deduction 1: 28 to 30 in between, 28 and 29 reduced, already reduced.
        val overlapping = ApprovedReduction(11, "1", d(27), d(31), 1)
        val result = MessBillCalculator.calculate(input(reductions = listOf(spanning, overlapping)))
        val line = result.lines.single()
        assertEquals(6, line.reductionDays)
        assertEquals(31 - 3 - 6, line.messDays)
        assertTrue(result.issues.any { it.code == "REDUCTION_SPANS_MONTHS" })
        assertTrue(result.issues.any { it.code == "REDUCTION_OVERLAP" })
    }

    @Test
    fun `leaving and arrival days are billed and the reduced days follow the leaving day, split by month`() {
        val apr = { day: Int -> LocalDate.of(2027, 4, day) }
        val may = { day: Int -> LocalDate.of(2027, 5, day) }
        fun dates(leave: LocalDate, arrival: LocalDate, deduction: Int) =
            MessBillCalculator.reducedDates(ApprovedReduction(1, "1", leave, arrival, deduction))
        // Leave 28 Apr, arrive 6 May, deduction 3: 29 Apr to 5 May is 7 days, 4 reduced:
        // 29, 30 Apr in the April bill, 1, 2 May in the May bill; 3 to 5 May and both ends billed.
        assertEquals(listOf(apr(29), apr(30), may(1), may(2)), dates(apr(28), may(6), 3))
        assertEquals(7L, ApprovedReduction(1, "1", apr(28), may(6), 3).daysInBetween)
        // Leave 25 Apr, arrive 4 May, deduction 3: 8 days in between, 5 reduced, all in April.
        assertEquals((26..30).map(apr), dates(apr(25), may(4), 3))
        // Deduction 0: every day in between, never the leaving or arrival day.
        assertEquals((26..29).map(apr), dates(apr(25), apr(30), 0))
        // Too few days in between: nothing, never negative.
        assertTrue(dates(apr(25), apr(28), 3).isEmpty())
        // A "to" date before the day before arrival ends the days that can be reduced.
        assertEquals(listOf(apr(26), apr(27)), MessBillCalculator.reducedDates(ApprovedReduction(1, "1", apr(25), apr(30), 0, toDate = apr(27))))

        // Older requests stored (leaving day to last day, both included) - deduction.
        // Leave 11 Dec, to 17 Dec, arrive 18 Dec, stored 4 -> deduction 3; recounted: 12..17 is 6, 3 reduced.
        val dec = { day: Int -> LocalDate.of(2026, 12, day) }
        assertEquals(3, ApprovedReduction.legacyDeduction(dec(11), dec(17), dec(18), 4))
        assertEquals(3, ApprovedReduction.legacyDeduction(dec(11), null, dec(18), 5))

        // In a bill: leave 28 Oct, arrive 12 Nov, deduction 3, stored 13 the old way:
        // 29 Oct to 11 Nov is 14 days, 11 reduced -> 29, 30, 31 Oct in October; the recount is shown.
        val leave = ApprovedReduction(30, "1", d(28), LocalDate.of(2026, 11, 12), 3, storedDays = 13)
        val result = MessBillCalculator.calculate(input(reductions = listOf(leave), tokens = emptyMap()))
        val line = result.lines.single()
        assertEquals(3, line.reductionDays)
        assertEquals(d(29), line.reductionsUsed.single().firstReducedDate)
        assertEquals(11L, line.reductionsUsed.single().approvedDays)
        assertTrue(result.issues.any { it.code == "REDUCTION_SPANS_MONTHS" })
        assertTrue(result.issues.any { it.code == "REDUCTION_RECOUNTED" && it.message.contains("reduces 11") }, result.issues.toString())
        // A request counted with the new rule is not reported as recounted.
        val fresh = MessBillCalculator.calculate(input(reductions = listOf(leave.copy(storedDays = 11)), tokens = emptyMap()))
        assertFalse(fresh.issues.any { it.code == "REDUCTION_RECOUNTED" })
    }

    @Test
    fun `a common reduction date inside an approved leave is counted once, as common`() {
        val leave = ApprovedReduction(12, "1", d(15), d(25), 2) // 16..24 in between, reduced 16..22, includes 20 and 21
        val line = MessBillCalculator.calculate(input(reductions = listOf(leave))).lines.single()
        assertEquals(3, line.commonDays)
        assertEquals(5, line.reductionDays)
        assertEquals(23, line.messDays)
    }

    private fun person(id: String, dept: String, year: Int, gender: String = "MALE") =
        BillStudent(id, "8301$id", "Student $id", dept, year, gender, "4007", listOf(stay()))

    @Test
    fun `a mess halt reduces only the students it targets, in full`() {
        val halt = MessHalt(d(5), d(9), "Symposium", listOf(HaltTarget(dept = "ECE", year = 3)))
        val students = listOf(person("1", "ECE", 3), person("2", "ECE", 2), person("3", "CSE", 3), person("4", "ece", 3, "FEMALE"))
        val result = MessBillCalculator.calculate(input(cfg = config().copy(messHalts = listOf(halt)), students = students, tokens = emptyMap()))
        val by = result.lines.associateBy { it.student.studentId }
        assertEquals(3 + 5, by.getValue("1").commonDays) // 5 halt days, no holiday deduction
        assertEquals(31 - 8, by.getValue("1").messDays)
        assertEquals(3, by.getValue("2").commonDays)
        assertEquals(3, by.getValue("3").commonDays)
        assertEquals(8, by.getValue("4").commonDays) // department matched regardless of case, either hostel
        assertEquals(listOf(0), by.getValue("1").haltsApplied)
        assertTrue(by.getValue("2").haltsApplied.isEmpty())
        // The daily divisor is the sum of the billed mess days.
        assertEquals(result.lines.sumOf { it.messDays.toLong() }, result.daily.divisor)
    }

    @Test
    fun `halt targets - hostel, department, year and any of several groups`() {
        val students = listOf(person("1", "CSE", 1), person("2", "ECE", 2, "FEMALE"), person("3", "MECH", 2))
        fun common(vararg t: HaltTarget) = MessBillCalculator.calculate(
            input(cfg = config(common = emptySet()).copy(messHalts = listOf(MessHalt(d(10), d(11), "Halt", t.toList()))), students = students, tokens = emptyMap())
        ).lines.associate { it.student.studentId to it.commonDays }
        assertEquals(mapOf("1" to 2, "2" to 2, "3" to 2), common(HaltTarget()))
        assertEquals(mapOf("1" to 0, "2" to 2, "3" to 0), common(HaltTarget(hostel = "KAVERI")))
        assertEquals(mapOf("1" to 0, "2" to 2, "3" to 2), common(HaltTarget(year = 2)))
        assertEquals(mapOf("1" to 2, "2" to 0, "3" to 2), common(HaltTarget(dept = "CSE"), HaltTarget(dept = "MECH")))
    }

    @Test
    fun `a halt overlapping an approved request and a common date reduces each day once`() {
        // Leave 15, arrive 25, deduction 2 reduces 7 days (16..22); the halt 17..19 and common dates 20, 21 overlap it.
        val leave = ApprovedReduction(12, "1", d(15), d(25), 2)
        val halt = MessHalt(d(17), d(19), "Exams", listOf(HaltTarget(year = 1)))
        val line = MessBillCalculator.calculate(
            input(cfg = config().copy(messHalts = listOf(halt)), reductions = listOf(leave), tokens = emptyMap())
        ).lines.single()
        assertEquals(3 + 3, line.commonDays) // 2, 20, 21 and 17, 18, 19
        assertEquals(2, line.reductionDays) // 16 and 22: 17 to 21 are already halt or common days
        assertEquals(31, line.commonDays + line.reductionDays + line.messDays + line.admissionDays)
    }

    @Test
    fun `a halt outside the month blocks finalization`() {
        val halt = MessHalt(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 2), "Wrong month", listOf(HaltTarget()))
        val result = MessBillCalculator.calculate(input(cfg = config().copy(messHalts = listOf(halt))))
        assertTrue(result.issues.any { it.code == "HALT_OUTSIDE_MONTH" && it.severity == Severity.BLOCKING })
    }

    @Test
    fun `a student whose stay ended before the month is not billed for it`() {
        val gone = student("2", stays = listOf(stay(to = LocalDate.of(2026, 9, 30))))
        val result = MessBillCalculator.calculate(input(students = listOf(student("1"), gone)))
        assertEquals(listOf("1"), result.lines.map { it.student.studentId })
        assertEquals(listOf("2"), result.excluded.map { it.first.studentId })
    }

    @Test
    fun `joining mid-month is an admission reduction and the joining day is charged`() {
        val line = MessBillCalculator.calculate(input(students = listOf(student("1", stays = listOf(stay(from = d(11))))))).lines.single()
        assertEquals(9, line.admissionDays) // 1..10 except the common date 2 Oct
        assertEquals(31 - 9 - 3, line.messDays)
        assertEquals(d(11), line.joinedOn)
        assertNull(line.vacatedOn)
    }

    @Test
    fun `leaving mid-month reduces the days after the last day, which is charged`() {
        val line = MessBillCalculator.calculate(
            input(students = listOf(student("1", stays = listOf(stay(to = d(15))))), tokens = emptyMap())
        ).lines.single()
        // 16..31 are after the last day: 16 days, of which 20 and 21 are common dates.
        assertEquals(14, line.reductionDays)
        assertEquals(3, line.commonDays) // 2 Oct inside the stay; 20 and 21 Oct are common dates, which come first
        assertEquals(15 - 1, line.messDays)
        assertEquals(d(15), line.vacatedOn)
        assertTrue(line.salaryApplies)
    }

    @Test
    fun `a departure planned inside the month ends the preview on that day and blocks finalizing`() {
        val planned = StayPeriod(1, null, d(15), "NEW", "New admission", "COURSE_COMPLETED", "Course completed", plannedExit = true)
        val result = MessBillCalculator.calculate(input(students = listOf(student("1", stays = listOf(planned))), tokens = emptyMap()))
        val line = result.lines.single()
        assertEquals(14, line.reductionDays)
        assertEquals(14, line.messDays)
        assertTrue(result.blocking)
        assertTrue(result.issues.any { it.code == "DEPARTURE_NOT_CONFIRMED" && it.severity == Severity.BLOCKING })
    }

    @Test
    fun `a departure planned after the month does not change or block the month`() {
        val planned = StayPeriod(1, null, LocalDate.of(2026, 11, 5), "NEW", "New admission", "COURSE_COMPLETED", "Course completed", plannedExit = true)
        val result = MessBillCalculator.calculate(input(students = listOf(student("1", stays = listOf(planned)))))
        assertEquals(28, result.lines.single().messDays)
        assertFalse(result.issues.any { it.code == "DEPARTURE_NOT_CONFIRMED" })
        assertFalse(result.blocking, result.issues.toString())
    }

    @Test
    fun `leaving and rejoining in one month bills both stays and reduces only the days between them`() {
        val st = student("1", stays = listOf(stay(to = d(8), id = 1), stay(from = d(14), id = 2)))
        val line = MessBillCalculator.calculate(input(students = listOf(st), tokens = emptyMap())).lines.single()
        assertEquals(0, line.admissionDays)
        assertEquals(5, line.reductionDays) // 9..13
        assertEquals(31 - 3 - 5, line.messDays)
        assertNull(line.joinedOn)
        assertNull(line.vacatedOn)
    }

    @Test
    fun `a transfer on the same day is one day, not two`() {
        // Stays that touch on the 10th would overlap: refused, so a day is never billed twice.
        val st = student("1", stays = listOf(stay(to = d(10), id = 1), stay(from = d(10), id = 2)))
        val result = MessBillCalculator.calculate(input(students = listOf(st), tokens = emptyMap()))
        assertEquals(28, result.lines.single().messDays)
        assertTrue(result.issues.any { it.code == "STAYS_OVERLAP" && it.severity == Severity.BLOCKING })
    }

    @Test
    fun `tokens after the last day are not billed and do not count in the divisor`() {
        val left = student("1", stays = listOf(stay(to = d(10))))
        val stayed = student("2")
        val tokenDates = mapOf(
            "1" to mapOf("Egg" to listOf(d(5), d(12), d(19))),
            "2" to mapOf("Egg" to listOf(d(5), d(12)))
        )
        val result = MessBillCalculator.calculate(input(students = listOf(left, stayed), tokenDates = tokenDates))
        val l1 = result.lines.single { it.student.studentId == "1" }
        assertEquals(1, l1.tokens.single { it.name == "Egg" }.count)
        assertEquals(2, l1.unbilledTokens)
        assertEquals(3L, result.token("Egg").consumed)
        assertTrue(result.issues.any { it.code == "TOKENS_OUTSIDE_STAY" && it.studentId == "1" })
    }

    @Test
    fun `approved leave after the last day is not reduced twice`() {
        val left = student("1", stays = listOf(stay(to = d(15))))
        val leave = ApprovedReduction(20, "1", d(9), d(26), 0) // reduced 10..25
        val line = MessBillCalculator.calculate(input(students = listOf(left), tokens = emptyMap(), reductions = listOf(leave))).lines.single()
        // 10..15 by the leave; 16..31 after leaving (20, 21 common). Every day is counted once.
        assertEquals(31, line.admissionDays + line.commonDays + line.reductionDays + line.messDays)
        assertEquals(9 - 1, line.messDays) // 1..9 except 2 Oct
        assertEquals(6, line.reductionsUsed.single().daysInMonth)
    }

    @Test
    fun `missing joining or last days block finalization instead of being guessed`() {
        val noJoin = student("1", stays = listOf(stay(joinMissing = true)))
        val noLast = student("2", stays = listOf(stay(lastDayMissing = true)))
        val result = MessBillCalculator.calculate(input(students = listOf(noJoin, noLast), tokens = emptyMap()))
        assertTrue(result.issues.any { it.code == "JOINING_DATE_MISSING" && it.studentId == "1" && it.severity == Severity.BLOCKING })
        assertTrue(result.issues.any { it.code == "LAST_DAY_MISSING" && it.studentId == "2" && it.severity == Severity.BLOCKING })
        // Provisionally the whole month, so nobody disappears from the bill.
        assertEquals(listOf(28, 28), result.lines.map { it.messDays })
    }

    @Test
    fun `the daily divisor counts only days inside stays`() {
        val students = listOf(student("1"), student("2", stays = listOf(stay(from = d(11)))), student("3", stays = listOf(stay(to = d(10)))))
        val result = MessBillCalculator.calculate(input(students = students, tokens = emptyMap()))
        assertEquals(28L + 19 + 9, result.daily.divisor)
        assertEquals(result.lines.sumOf { it.messDays.toLong() }, result.daily.divisor)
        assertEquals(3L, result.salary.divisor)
    }

    @Test
    fun `missing rates block finalization, zero divisors are reported`() {
        val result = MessBillCalculator.calculate(input(cfg = config(daily = null), tokens = emptyMap()))
        assertTrue(result.blocking)
        assertTrue(result.issues.any { it.code == "RATE_NOT_APPROVED" && it.message.contains("daily mess") })
        // Egg and Chicken have purchase amounts but nobody consumed a token.
        assertEquals(2, result.issues.count { it.code == "ZERO_DIVISOR" })
        assertNull(result.token("Egg").rate.calculated)
    }

    @Test
    fun `a token type the mess head adds appears by itself and needs its purchase and rate`() {
        // The office has entered Egg and Chicken; students also consumed a token type added to the menu later.
        val added = "Mutton"
        val result = MessBillCalculator.calculate(
            input(tokens = mapOf("1" to mapOf("Egg" to 2, "Chicken" to 2, added to 3)), menuOrder = listOf("Egg", added, "Chicken"))
        )
        assertEquals(listOf("Egg", added, "Chicken"), result.tokens.map { it.name })
        assertEquals(3L, result.token(added).consumed)
        assertTrue(result.issues.any { it.code == "AMOUNT_MISSING" && it.message == "$added purchase amount is not entered." })
        assertTrue(result.issues.any { it.code == "RATE_NOT_APPROVED" && it.message.contains(added) })
        assertTrue(result.blocking)
        // Until its rate is approved the new type adds nothing to the bill; every line still lists it.
        val line = result.lines.single()
        assertEquals(listOf("Egg", added, "Chicken"), line.tokens.map { it.name })
        assertEquals(bd("0.00"), line.tokens[1].amount)

        val entered = config().let { it.copy(tokenCharges = it.tokenCharges + TokenCharge(added, bd("300.00"), bd("100"))) }
        val billed = MessBillCalculator.calculate(
            input(cfg = entered, tokens = mapOf("1" to mapOf("Egg" to 2, "Chicken" to 2, added to 3)), menuOrder = listOf("Egg", added, "Chicken"))
        )
        assertFalse(billed.blocking, billed.issues.toString())
        assertEquals(bd("300.00"), billed.lines.single().tokens[1].amount)
        assertEquals(bd("2396.00"), billed.lines.single().currentAmount)
    }

    @Test
    fun `token types follow the weekly menu and list only what was consumed or entered`() {
        // On the menu but neither consumed nor entered this month: not listed.
        // Consumed but no longer on the menu: listed after the menu's tokens.
        val result = MessBillCalculator.calculate(
            input(
                cfg = config().copy(tokenCharges = emptyList()),
                tokens = mapOf("1" to mapOf("Chicken" to 1, "Old Special" to 1)),
                menuOrder = listOf("Egg", "Chicken")
            )
        )
        assertEquals(listOf("Chicken", "Old Special"), result.tokens.map { it.name })
        // A type entered by the office but not consumed is still listed, so its figures are not lost.
        val entered = MessBillCalculator.calculate(input(tokens = mapOf("1" to mapOf("Chicken" to 1))))
        assertEquals(listOf("Egg", "Chicken"), entered.tokens.map { it.name })
        assertEquals(0L, entered.token("Egg").consumed)
    }

    @Test
    fun `students joining after the month are left out, students without a hostel block`() {
        val late = student("2", stays = listOf(stay(from = LocalDate.of(2026, 11, 3))))
        val noHostel = student("3", gender = "")
        val result = MessBillCalculator.calculate(input(students = listOf(student("1"), late, noHostel)))
        assertEquals(listOf("2"), result.excluded.map { it.first.studentId })
        assertTrue(result.issues.any { it.code == "NO_HOSTEL" && it.studentId == "3" })
    }

    @Test
    fun `extra expense items of the month are part of the total expense`() {
        val base = MessBillCalculator.calculate(input())
        val withPasta = MessBillCalculator.calculate(input(cfg = config().copy(extraExpenses = listOf(ExtraExpense("Pasta", bd("1250.50"))))))
        assertEquals(base.totalExpense!! + bd("1250.50"), withPasta.totalExpense)
        assertEquals(base.netExpense!! + bd("1250.50"), withPasta.netExpense)
    }

    @Test
    fun `a request still waiting for approval blocks finalizing the month`() {
        val result = MessBillCalculator.calculate(input().copy(pendingReductions = 2))
        val issue = result.issues.single { it.code == "REDUCTIONS_PENDING" }
        assertEquals(Severity.BLOCKING, issue.severity)
        assertTrue(result.blocking)
    }

    @Test
    fun `two approved reductions in one month add up - 2 days and 3 days reduce 5`() {
        // Leave 5, arrive 11: 6 to 10 in between (5), less 3 = 2 reduced.
        // Leave 15, arrive 22: 16 to 21 in between (6), less 3 = 3 reduced.
        val first = ApprovedReduction(20, "1", d(5), d(11), 3)
        val second = ApprovedReduction(21, "1", d(15), d(22), 3)
        val line = MessBillCalculator.calculate(input(reductions = listOf(first, second))).lines.single()
        assertEquals(5, line.reductionDays)
        assertEquals(31 - 3 - 5, line.messDays)
    }

    @Test
    fun `tokens dated while away on an approved reduction are not billed, even on deducted days`() {
        // Leave 5, arrive 11: away 5 to 10 (6 and 7 reduced, 8 to 10 still billed as the deduction).
        val leave = ApprovedReduction(22, "1", d(5), d(11), 3)
        val result = MessBillCalculator.calculate(input(
            reductions = listOf(leave),
            tokenDates = mapOf("1" to mapOf("Egg" to listOf(d(5), d(9), d(11)), "Chicken" to listOf(d(6))))
        ))
        val line = result.lines.single()
        // Only the arrival date token remains chargeable.
        assertEquals(listOf(LineToken("Egg", 1, bd("7.00")), LineToken("Chicken", 0, bd("0.00"))), line.tokens)
        val issue = result.issues.single { it.code == "TOKENS_WHILE_AWAY" }
        assertEquals(Severity.WARNING, issue.severity)
        assertTrue(issue.message.contains("3 tokens"), issue.message)
        assertEquals(1L, result.token("Egg").rate.divisor)
    }

    @Test
    fun `bread and jam and miscellaneous may be left blank and count as 0, main expenses may not`() {
        val base = MessBillCalculator.calculate(input())
        val blank = MessBillCalculator.calculate(input(cfg = config().copy(breadJam = null, miscellaneous = null)))
        assertEquals(base.totalExpense!! - bd("14392.00") - bd("5600.00"), blank.totalExpense)
        assertTrue(blank.issues.none { it.code == "AMOUNT_MISSING" }, blank.issues.toString())

        val noGrocery = MessBillCalculator.calculate(input(cfg = config().copy(grocery = null)))
        assertNull(noGrocery.totalExpense)
        assertEquals(listOf("Grocery amount is not entered."), noGrocery.issues.filter { it.code == "AMOUNT_MISSING" }.map { it.message })
        assertTrue(noGrocery.blocking)
    }
}
