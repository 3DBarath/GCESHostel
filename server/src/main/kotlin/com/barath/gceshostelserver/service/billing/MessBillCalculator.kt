package com.barath.gceshostelserver.service.billing

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth

/** The two hostels. A student's hostel follows the central gender record. */
enum class Hostel(val gender: String, val reportName: String) {
    POTHIGAI("MALE", "POTHIGAI BOYS HOSTEL"),
    KAVERI("FEMALE", "KAVERI GIRLS HOSTEL");

    companion object {
        fun ofGender(gender: String?): Hostel? = entries.firstOrNull { it.gender.equals(gender?.trim(), ignoreCase = true) }
    }
}

/** A resident as read from the central GCESHostel records. */
data class BillStudent(
    val studentId: String,
    val registerNo: String?,
    val name: String,
    val dept: String?,
    val year: Int?,
    val gender: String?,
    val roomNumber: String?,
    /** The student's hostel stays that touch the month. A day is billable only inside a stay. */
    val stays: List<StayPeriod>,
    /** The room at the start of the month, when the student moved during it. */
    val roomMovedFrom: String? = null,
    val roomMovedOn: LocalDate? = null,
    /** False once the student's account has been removed (they are billed for their days in the hostel). */
    val accountActive: Boolean = true
)

/**
 * One continuous period in the hostel. [from] is the first day in the hostel and
 * [to] the last; both days are charged. Null means "before this month" for [from]
 * and "still in the hostel" for [to]. A date that was never recorded is null too,
 * with [joinMissing] or [lastDayMissing] set, and blocks finalization.
 */
data class StayPeriod(
    val stayId: Long,
    val from: LocalDate?,
    val to: LocalDate?,
    val admissionCategory: String,
    val admissionLabel: String,
    val exitReason: String? = null,
    val exitLabel: String? = null,
    val joinMissing: Boolean = false,
    val lastDayMissing: Boolean = false,
    val accountCreatedOn: LocalDate? = null,
    /** [to] is a departure planned in advance; the student has not been removed yet. */
    val plannedExit: Boolean = false
) {
    fun covers(day: LocalDate) = (from == null || !day.isBefore(from)) && (to == null || !day.isAfter(to))
}

/**
 * Who a mess halt applies to. A null field matches everyone, so an empty target
 * is every student; {dept = "ECE", year = 3} is third-year ECE only.
 */
data class AdditionalCharge(
    val label: String,
    val amount: BigDecimal,
    val dept: String? = null,
    val year: Int? = null
) {
    fun appliesTo(student: BillStudent) = HaltTarget(dept = dept, year = year).matches(student)
}

data class HaltTarget(val hostel: String? = null, val dept: String? = null, val year: Int? = null) {
    fun matches(student: BillStudent): Boolean =
        (hostel == null || Hostel.ofGender(student.gender)?.name == hostel) &&
            (dept == null || dept.equals(student.dept?.trim(), ignoreCase = true)) &&
            (year == null || year == student.year)

    fun describe(): String = listOfNotNull(
        year?.let { "year $it" },
        dept,
        hostel?.let { h -> Hostel.entries.firstOrNull { it.name == h }?.reportName ?: h }
    ).joinToString(" ").ifEmpty { "all students" }
}

/**
 * A direct mess reduction: the mess was closed for a group of students from
 * [from] to [to] (both included). Those days are not charged to a matching
 * student, in full: no holiday deduction applies, unlike an individual
 * request. A student matches when any target matches.
 */
data class MessHalt(val from: LocalDate, val to: LocalDate, val reason: String, val targets: List<HaltTarget>) {
    fun appliesTo(student: BillStudent) = targets.any { it.matches(student) }
    fun dates(): List<LocalDate> = generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.toList()
    fun describe(): String = targets.joinToString(", ") { it.describe() }
}

/**
 * An approved MessReduction request, already matched to a central student.
 *
 * The leaving day and the arrival day are always billed; only the days in
 * between can be reduced, less the [deduction] (Mess Reduction's
 * HOLIDAY_DEDUCTION_DAYS when the request was counted). The reduced days are the
 * ones right after the leaving day, so each month's bill gets those that fall in
 * it. Example: deduction 3, leave 28 Apr, arrive 6 May: 29 Apr to 5 May is 7
 * days, 4 are reduced (29, 30 Apr in April; 1, 2 May in May). Mess Reduction
 * counts and splits requests by the same rule (ReducedDays, HolidayReportHelper).
 */
data class ApprovedReduction(
    val formId: Long,
    val studentId: String,
    val leaveDate: LocalDate,
    val arrivalDate: LocalDate,
    val deduction: Int,
    /** The request's optional "to" date: the last day away, when before the day before arrival. */
    val toDate: LocalDate? = null,
    /** The days stored on the request, which older requests counted the old way. */
    val storedDays: Long? = null
) {
    /** The last day that can be reduced: the day before arrival, or the "to" date when earlier. */
    val lastAwayDay: LocalDate
        get() = arrivalDate.minusDays(1).let { if (toDate != null && toDate.isBefore(it)) toDate else it }

    /** Days strictly between the leaving day and the arrival day (capped by the "to" date). */
    val daysInBetween: Long
        get() = if (lastAwayDay.isAfter(leaveDate)) java.time.temporal.ChronoUnit.DAYS.between(leaveDate, lastAwayDay) else 0

    val reducedDays: Long
        get() = maxOf(0L, daysInBetween - maxOf(0, deduction))

    /** Token eligibility follows physical absence, independently of the financial deduction. */
    fun awayDates(): List<LocalDate> =
        (0L until java.time.temporal.ChronoUnit.DAYS.between(leaveDate, arrivalDate)).map { leaveDate.plusDays(it) }

    companion object {
        /**
         * The deduction of a request saved before requests recorded it: they stored
         * (days from the leaving day to the last day, both included) minus the deduction.
         */
        fun legacyDeduction(leaveDate: LocalDate, toDate: LocalDate?, arrivalDate: LocalDate, storedDays: Long): Int {
            val end = toDate ?: arrivalDate
            val inclusive = if (end.isBefore(leaveDate)) 0 else java.time.temporal.ChronoUnit.DAYS.between(leaveDate, end) + 1
            return maxOf(0L, inclusive - storedDays).toInt()
        }
    }
}

/**
 * Per-student values the office decides for one month. Joining and leaving
 * dates are not here: they belong to the student's hostel stays.
 */
data class BillAdjustment(
    val previousDues: BigDecimal = BigDecimal.ZERO,
    val remarks: String? = null
)

/**
 * What the office entered for one token type (a token the mess head created in
 * the weekly menu, such as Egg or Chicken): the month's purchase total and the
 * approved rate per token. Null means "not entered yet".
 */
data class TokenCharge(val name: String, val purchase: BigDecimal?, val approvedRate: BigDecimal?)

/** Office-entered figures for one month. A null amount means "not entered yet". */
data class BillConfig(
    val month: YearMonth,
    val grocery: BigDecimal?,
    val rice: BigDecimal?,
    val vegetables: BigDecimal?,
    val milk: BigDecimal?,
    val gas: BigDecimal?,
    val miscellaneous: BigDecimal?,
    val breadJam: BigDecimal?,
    val guestIncome: BigDecimal?,
    val workersSalary: BigDecimal?,
    val approvedDailyRate: BigDecimal?,
    val approvedSalaryRate: BigDecimal?,
    val commonReductionDates: Set<LocalDate>,
    val tokenCharges: List<TokenCharge> = emptyList(),
    /** Mess halts for chosen groups of students (direct reductions). */
    val messHalts: List<MessHalt> = emptyList(),
    /** Expense items the office added for this month only, beyond the standard ones (for example "Pasta"). */
    val extraExpenses: List<ExtraExpense> = emptyList(),
    val additionalCharges: List<AdditionalCharge> = emptyList()
) {
    fun charge(name: String): TokenCharge? = tokenCharges.firstOrNull { it.name == name }
}

data class BillInput(
    val config: BillConfig,
    val students: List<BillStudent>,
    /** studentId -> tokenName -> dates of the archived (consumed) tokens in the month, one entry per token */
    val tokenDates: Map<String, Map<String, List<LocalDate>>>,
    val reductions: List<ApprovedReduction>,
    val adjustments: Map<String, BillAdjustment>,
    /** Approved forms touching the month that could not be matched to a central student. */
    val unmatchedReductions: List<String>,
    /** Requests that touch the month but are still waiting for a decision. */
    val pendingReductions: Int,
    /** Token names in weekly-menu order (day, then meal), as the mess head arranged them. */
    val menuOrder: List<String> = emptyList(),
    /** Students the loader found but who are not billed this month, with the reason. */
    val excluded: List<Pair<BillStudent, String>> = emptyList()
)

/** An expense item added for one month's bill, with its amount. Part of the total expense. */
data class ExtraExpense(val label: String, val amount: BigDecimal)

enum class Severity { BLOCKING, WARNING }

data class BillIssue(val severity: Severity, val code: String, val message: String, val studentId: String? = null)

/** How one MessReduction form contributed to this month. */
data class ReductionUse(
    val formId: Long,
    val leaveDate: LocalDate,
    val arrivalDate: LocalDate,
    val approvedDays: Long,
    val firstReducedDate: LocalDate?,
    val daysInMonth: Int
)

/** A student's consumption and charge for one token type. */
data class LineToken(val name: String, val count: Int, val amount: BigDecimal)

data class BillLine(
    val student: BillStudent,
    val hostel: Hostel?,
    val monthDays: Int,
    val admissionDays: Int,
    val commonDays: Int,
    val reductionDays: Int,
    val messDays: Int,
    val messAmount: BigDecimal,
    /** One entry per token type of the month, in the month's token order. */
    val tokens: List<LineToken>,
    val salaryAmount: BigDecimal,
    val currentAmount: BigDecimal,
    val previousDues: BigDecimal,
    val totalAmount: BigDecimal,
    val adjustment: BillAdjustment,
    val reductionsUsed: List<ReductionUse>,
    val salaryApplies: Boolean,
    /** First day in the hostel, when the student was not in the hostel on the 1st. */
    val joinedOn: LocalDate?,
    /** Last day in the hostel, when the student was not in the hostel at the end of the month. */
    val vacatedOn: LocalDate?,
    /** Tokens dated outside the student's stays: not billed. */
    val unbilledTokens: Int,
    /** The month's mess halts that apply to this student, as positions in [BillConfig.messHalts]. */
    val haltsApplied: List<Int> = emptyList(),
    val additionalAmount: BigDecimal = BigDecimal.ZERO
)

data class RateFigure(
    val amount: BigDecimal?,
    val divisor: Long,
    val calculated: BigDecimal?,
    val suggested: BigDecimal?,
    val approved: BigDecimal?
)

/** A token type billed this month: tokens consumed in both hostels and its rate. */
data class TokenRate(val name: String, val consumed: Long, val rate: RateFigure)

data class BillResult(
    val month: YearMonth,
    val totalExpense: BigDecimal?,
    val netExpense: BigDecimal?,
    val daily: RateFigure,
    val salary: RateFigure,
    /** The month's token types in menu order, each with its own rate. */
    val tokens: List<TokenRate>,
    val lines: List<BillLine>,
    val excluded: List<Pair<BillStudent, String>>,
    val issues: List<BillIssue>
) {
    val blocking: Boolean get() = issues.any { it.severity == Severity.BLOCKING }
}

/**
 * The monthly mess bill, as in the official report:
 *
 *   mess days      = month days - admission reduction - common reduction - individual reduction
 *
 * Common reduction is the direct reduction: the dates the mess was closed for
 * everyone, plus the mess halts the office set for a group of students (a
 * hostel, departments, years, or department and year). Each is reduced in full.
 * Individual reduction is the indirect one: approved MessReduction requests,
 * already net of the holiday deduction.
 *   mess bill      = mess days x approved daily rate
 *   token cost     = consumed tokens of a type x that type's approved rate,
 *                    for every token type of the month (for example Egg and Chicken)
 *   workers salary = approved salary share, for students with at least one mess day
 *   current bill   = mess bill + every token cost + workers salary
 *   total          = current bill + previous dues
 *
 * Every day of the month falls in exactly one class, in this order, so no day is
 * reduced twice: common reduction date (for everyone, or a mess halt that
 * applies to the student); outside the student's hostel stays,
 * before the first one (admission reduction) or after leaving or between two
 * stays (individual reduction); approved MessReduction leave (individual
 * reduction); otherwise a mess day. Joining and last days are inside the stay,
 * so both are charged, and a day shared by a stay ending and the next one
 * starting is counted once. Approved leave reduces only days inside a stay.
 *
 * Tokens are billed only on days inside a stay: a token dated after the student
 * left (for example an auto-subscription that ran before the departure was
 * recorded) is not billed and does not count in its type's divisor.
 *
 * Token types are not fixed. They are the tokens the mess head created in the
 * weekly menu that students consumed this month, plus any type the office has
 * entered figures for. A new token type appears by itself and needs its purchase
 * total and approved rate before the month can be finalized.
 *
 * Calculated rates divide the month's amounts by figures from the same data:
 * net expense / total mess days, a token type's purchase / tokens of that type
 * consumed, salary / students with mess days. The office approves the rate
 * actually charged; the suggestion is the calculated rate rounded to the rupee.
 */
object MessBillCalculator {

    private val ZERO = BigDecimal.ZERO.setScale(2)
    private const val RATE_SCALE = 4

    fun calculate(input: BillInput): BillResult {
        val cfg = input.config
        val month = cfg.month
        val first = month.atDay(1)
        val last = month.atEndOfMonth()
        val monthDays = month.lengthOfMonth()
        val issues = mutableListOf<BillIssue>()

        val commonDates = cfg.commonReductionDates.filter { !it.isBefore(first) && !it.isAfter(last) }.toSet()
        if (commonDates.size != cfg.commonReductionDates.size) {
            issues += BillIssue(Severity.BLOCKING, "COMMON_DATE_OUTSIDE_MONTH", "A common reduction date is outside $month.")
        }

        input.config.messHalts.forEachIndexed { i, h ->
            if (h.from.isBefore(first) || h.to.isAfter(last) || h.to.isBefore(h.from)) {
                issues += BillIssue(Severity.BLOCKING, "HALT_OUTSIDE_MONTH", "Mess halt ${i + 1} (${h.from} to ${h.to}) is not inside $month.")
            }
        }

        val days = generateSequence(first) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }.toList()
        val memberDaysBy = input.students.associate { st -> st.studentId to days.filter { d -> st.stays.any { it.covers(d) } }.toSet() }
        // Token types come from billable tokens only, so a type consumed only outside the stays asks for nothing.
        val billableDates = input.tokenDates.mapValues { (sid, byName) ->
            val m = memberDaysBy[sid].orEmpty()
            byName.mapValues { (_, ds) -> ds.filter { it in m } }
        }
        val tokenTypes = tokenTypes(input.copy(tokenDates = billableDates))
        val reductionsByStudent = input.reductions.groupBy { it.studentId }
        val excluded = input.excluded.toMutableList()
        val lineDrafts = mutableListOf<LineDraft>()

        for (student in input.students) {
            val adj = input.adjustments[student.studentId] ?: BillAdjustment()
            // Direct reductions for this student: the dates closed for everyone and every halt that applies to them.
            val haltsApplied = cfg.messHalts.withIndex().filter { it.value.appliesTo(student) }.map { it.index }
            val commonForStudent = commonDates + haltsApplied.flatMap { i ->
                cfg.messHalts[i].dates().filter { !it.isBefore(first) && !it.isAfter(last) }
            }
            val stays = student.stays.sortedWith(compareBy(nullsFirst()) { it.from })
            val memberDays = memberDaysBy.getValue(student.studentId)
            if (memberDays.isEmpty()) {
                excluded += student to "Not in the hostel during $month."
                continue
            }
            val hostel = Hostel.ofGender(student.gender)
            if (hostel == null) {
                issues += BillIssue(Severity.BLOCKING, "NO_HOSTEL", "${label(student)} has no hostel: gender is \"${student.gender ?: ""}\".", student.studentId)
            }
            if (student.registerNo.isNullOrBlank()) {
                issues += BillIssue(Severity.WARNING, "NO_REGISTER_NO", "${label(student)} has no register number.", student.studentId)
            }
            if (student.roomNumber.isNullOrBlank()) {
                issues += BillIssue(Severity.WARNING, "NO_ROOM", "${label(student)} has no room number recorded for this month. The bill leaves the room blank.", student.studentId)
            }
            if (student.roomMovedFrom != null && !student.roomNumber.isNullOrBlank()) {
                issues += BillIssue(
                    Severity.WARNING, "ROOM_CHANGED",
                    "${label(student)} moved from room ${student.roomMovedFrom} to ${student.roomNumber}${student.roomMovedOn?.let { " on $it" } ?: ""}. The bill shows ${student.roomNumber}, the room at the end of the month.",
                    student.studentId
                )
            }

            // Hostel stays: a missing date is never assumed. Until it is recorded the
            // student is billed for the whole month on that side, and the month cannot be finalized.
            stays.filter { it.joinMissing }.forEach {
                issues += BillIssue(
                    Severity.BLOCKING, "JOINING_DATE_MISSING",
                    "${label(student)} has no joining date${it.accountCreatedOn?.let { c -> " (added on $c)" } ?: ""}. Record the day they joined the hostel; until then the whole month is counted.",
                    student.studentId
                )
            }
            // A departure planned inside the month is not yet a fact: the bill cannot be
            // finalized on it until the office records the exit or cancels the plan.
            stays.filter { it.plannedExit && it.to != null && !it.to.isAfter(last) }.forEach {
                issues += BillIssue(
                    Severity.BLOCKING, "DEPARTURE_NOT_CONFIRMED",
                    "${label(student)} is planned to leave the hostel on ${it.to}${it.exitLabel?.let { r -> " (${r.lowercase()})" } ?: ""}. The preview ends the bill on that day. Before finalizing, record the exit once they have left, or cancel the plan.",
                    student.studentId
                )
            }
            stays.filter { it.lastDayMissing }.forEach {
                issues += BillIssue(
                    Severity.BLOCKING, "LAST_DAY_MISSING",
                    "${label(student)} has left the hostel${it.exitLabel?.let { r -> " (${r.lowercase()})" } ?: ""}, but their last day there is not recorded. Record it; until then the whole month is counted.",
                    student.studentId
                )
            }
            stays.zipWithNext().forEach { (a, b) ->
                if (a.to == null || b.from == null || !b.from.isAfter(a.to)) {
                    issues += BillIssue(
                        Severity.BLOCKING, "STAYS_OVERLAP",
                        "${label(student)} has two hostel stays that overlap or have no dates between them. Correct the dates so each day belongs to one stay.",
                        student.studentId
                    )
                }
            }
            val firstMemberDay = memberDays.minOrNull()!!
            val joinedOn = if (first !in memberDays) firstMemberDay else null
            val vacatedOn = if (last !in memberDays) memberDays.maxOrNull() else null

            // Individual reduction dates from approved MessReduction forms, inside the stays only.
            val reduced = sortedSetOf<LocalDate>()
            val uses = mutableListOf<ReductionUse>()
            val studentForms = reductionsByStudent[student.studentId].orEmpty().sortedBy { it.leaveDate }
            for (form in studentForms) {
                val dates = reducedDates(form)
                if (form.reducedDays <= 0) {
                    issues += BillIssue(
                        Severity.WARNING, "REDUCTION_NO_DAYS",
                        "Reduction #${form.formId} of ${label(student)} (${form.leaveDate} to ${form.arrivalDate}) has ${form.daysInBetween} day${if (form.daysInBetween == 1L) "" else "s"} between leaving and arrival and a deduction of ${form.deduction}, so no day is reduced.",
                        student.studentId
                    )
                }
                if (form.storedDays != null && form.storedDays != form.reducedDays) {
                    issues += BillIssue(
                        Severity.WARNING, "REDUCTION_RECOUNTED",
                        "Reduction #${form.formId} of ${label(student)} stored ${form.storedDays} days, counted with the leaving day included. The bill reduces ${form.reducedDays}: the leaving day (${form.leaveDate}) and the arrival day (${form.arrivalDate}) are billed, and ${form.deduction} days are deducted from the days in between.",
                        student.studentId
                    )
                }
                val inMonth = dates.filter { !it.isBefore(first) && !it.isAfter(last) }
                val outsideStay = inMonth.filter { it !in memberDays }
                val applied = inMonth.filter { it in memberDays }
                if (applied.any { it in reduced }) {
                    issues += BillIssue(
                        Severity.WARNING, "REDUCTION_OVERLAP",
                        "Reduction #${form.formId} of ${label(student)} overlaps another approved reduction; overlapping days are counted once.",
                        student.studentId
                    )
                }
                if (outsideStay.isNotEmpty()) {
                    issues += BillIssue(
                        Severity.WARNING, "REDUCTION_OUTSIDE_STAY",
                        "Reduction #${form.formId} of ${label(student)} covers ${outsideStay.size} day${if (outsideStay.size == 1) "" else "s"} when they were not in the hostel; those days are already not charged and are not reduced again.",
                        student.studentId
                    )
                }
                if (dates.any { it.isBefore(first) || it.isAfter(last) }) {
                    issues += BillIssue(
                        Severity.WARNING, "REDUCTION_SPANS_MONTHS",
                        "Reduction #${form.formId} of ${label(student)} (${form.leaveDate} to ${form.arrivalDate}) spans months; ${inMonth.size} of its ${dates.size} reduced days fall in this month.",
                        student.studentId
                    )
                }
                reduced.addAll(applied)
                uses += ReductionUse(form.formId, form.leaveDate, form.arrivalDate, form.reducedDays, dates.firstOrNull(), applied.size)
            }

            var admission = 0
            var common = 0
            var individual = 0
            var mess = 0
            for (day in days) {
                when {
                    day in commonForStudent -> common++
                    day !in memberDays && day.isBefore(firstMemberDay) -> admission++
                    day !in memberDays || day in reduced -> individual++
                    else -> mess++
                }
            }

            // Tokens: billed only on days inside a stay, and never on a day the student
            // is away on an approved reduction (between leaving and arrival).
            val away = studentForms.flatMap { it.awayDates() }.toSet()
            val dated = input.tokenDates[student.studentId].orEmpty()
            val tokenCounts = tokenTypes.map { name -> dated[name].orEmpty().count { it in memberDays && it !in away } }
            val outside = dated.values.flatten().count { it !in memberDays }
            if (outside > 0) {
                issues += BillIssue(
                    Severity.WARNING, "TOKENS_OUTSIDE_STAY",
                    "${label(student)} has " + (if (outside == 1) "1 token dated on a day they were not in the hostel; it is not billed."
                        else "$outside tokens dated on days they were not in the hostel; they are not billed."),
                    student.studentId
                )
            }
            // Tokens on a direct-reduction day inside a stay: billed as consumed, flagged for review.
            val onHalt = dated.values.flatten().count { it in memberDays && it in commonForStudent }
            if (onHalt > 0) {
                issues += BillIssue(
                    Severity.WARNING, "TOKENS_ON_COMMON_DAYS",
                    "${label(student)} has " + (if (onHalt == 1) "1 token on a day the mess was halted for them; it is billed because it was booked and not cancelled."
                        else "$onHalt tokens on days the mess was halted for them; they are billed because they were booked and not cancelled."),
                    student.studentId
                )
            }
            // Tokens dated while away on an approved reduction: not billed, shown for review.
            val onLeave = dated.values.flatten().count { it in memberDays && it in away }
            if (onLeave > 0) {
                issues += BillIssue(
                    Severity.WARNING, "TOKENS_WHILE_AWAY",
                    "${label(student)} has " + (if (onLeave == 1) "1 token dated while away on an approved mess reduction; it is not billed."
                        else "$onLeave tokens dated while away on an approved mess reduction; they are not billed."),
                    student.studentId
                )
            }

            lineDrafts += LineDraft(student, hostel, adj, admission, common, individual, mess, tokenCounts, uses, joinedOn, vacatedOn, outside, haltsApplied)
        }

        // Divisors come from the same lines that are billed.
        val totalMessDays = lineDrafts.sumOf { it.mess.toLong() }
        val salaryStudents = lineDrafts.count { it.mess > 0 }.toLong()

        // Miscellaneous and bread and jam are not bought every month: blank counts as 0.
        // The main expenses must be entered, so a forgotten one cannot slip through.
        val expenseParts = listOf(cfg.grocery, cfg.rice, cfg.vegetables, cfg.milk, cfg.gas,
            cfg.miscellaneous ?: BigDecimal.ZERO, cfg.breadJam ?: BigDecimal.ZERO)
        val totalExpense = if (expenseParts.all { it != null })
            (expenseParts.sumOf { it!! } + cfg.extraExpenses.sumOf { it.amount }).setScale(2) else null
        val netExpense = if (totalExpense != null && cfg.guestIncome != null) totalExpense.subtract(cfg.guestIncome).setScale(2) else null

        (
            listOf(
                "Grocery" to cfg.grocery, "Rice" to cfg.rice, "Vegetables" to cfg.vegetables, "Milk" to cfg.milk,
                "Gas" to cfg.gas,
                "Less income (guest mess bill)" to cfg.guestIncome, "Mess workers salary" to cfg.workersSalary
            ) + tokenTypes.map { "$it purchase" to cfg.charge(it)?.purchase }
        ).filter { it.second == null }.forEach {
            issues += BillIssue(Severity.BLOCKING, "AMOUNT_MISSING", "${it.first} amount is not entered.")
        }
        if (netExpense != null && netExpense.signum() < 0) {
            issues += BillIssue(Severity.BLOCKING, "NET_EXPENSE_NEGATIVE", "Guest income is larger than the total expense.")
        }

        val daily = rate(netExpense, totalMessDays, cfg.approvedDailyRate, "daily mess", "total mess days", issues)
        val tokens = tokenTypes.mapIndexed { i, name ->
            val consumed = lineDrafts.sumOf { it.tokenCounts[i].toLong() }
            val c = cfg.charge(name)
            TokenRate(name, consumed, rate(c?.purchase, consumed, c?.approvedRate, name, "$name tokens consumed", issues))
        }
        val salary = rate(cfg.workersSalary, salaryStudents, cfg.approvedSalaryRate, "mess workers salary", "students with mess days", issues)

        if (input.unmatchedReductions.isNotEmpty()) {
            issues += BillIssue(
                Severity.BLOCKING, "REDUCTION_UNMATCHED",
                "Approved reductions for register numbers ${input.unmatchedReductions.distinct().joinToString(", ")} do not match any student billed this month and are not applied."
            )
        }
        // Approval cut-off: the month cannot be finalized while a request touching it waits, or
        // the student would be billed for days that are about to be reduced.
        if (input.pendingReductions > 0) {
            issues += BillIssue(
                Severity.BLOCKING, "REDUCTIONS_PENDING",
                if (input.pendingReductions == 1) "1 mess reduction request for this month is still waiting for approval. Ask the staff to decide it before finalizing."
                else "${input.pendingReductions} mess reduction requests for this month are still waiting for approval. Ask the staff to decide them before finalizing."
            )
        }

        val lines = lineDrafts.map { d ->
            val messAmount = money(daily.approved?.multiply(BigDecimal(d.mess)))
            val lineTokens = tokens.mapIndexed { i, t ->
                LineToken(t.name, d.tokenCounts[i], money(t.rate.approved?.multiply(BigDecimal(d.tokenCounts[i]))))
            }
            val salaryApplies = d.mess > 0
            val salaryAmount = if (salaryApplies) money(salary.approved) else ZERO
            val additional = money(cfg.additionalCharges.filter { it.appliesTo(d.student) }.sumOf { it.amount })
            val current = lineTokens.fold(messAmount + salaryAmount + additional) { sum, t -> sum + t.amount }
            val previous = d.adj.previousDues.setScale(2, RoundingMode.HALF_UP)
            BillLine(
                student = d.student, hostel = d.hostel, monthDays = monthDays,
                admissionDays = d.admission, commonDays = d.common, reductionDays = d.individual, messDays = d.mess,
                messAmount = messAmount, tokens = lineTokens,
                salaryAmount = salaryAmount, additionalAmount = additional, currentAmount = current, previousDues = previous,
                totalAmount = current + previous, adjustment = d.adj, reductionsUsed = d.uses,
                salaryApplies = salaryApplies, joinedOn = d.joinedOn, vacatedOn = d.vacatedOn, unbilledTokens = d.unbilledTokens,
                haltsApplied = d.haltsApplied
            )
        }.sortedWith(reportOrder)

        return BillResult(
            month = month, totalExpense = totalExpense, netExpense = netExpense,
            daily = daily, salary = salary, tokens = tokens,
            lines = lines, excluded = excluded, issues = issues
        )
    }

    /**
     * The month's token types: every token consumed this month and every type
     * the office has entered figures for, in weekly-menu order. Types no longer
     * on the menu follow, in name order.
     */
    fun tokenTypes(input: BillInput): List<String> {
        val consumed = input.tokenDates.values.flatMap { byName -> byName.filterValues { it.isNotEmpty() }.keys }
        val entered = input.config.tokenCharges.filter { it.purchase != null || it.approvedRate != null }.map { it.name }
        val position = input.menuOrder.withIndex().associate { (i, n) -> n to i }
        return (consumed + entered).distinct()
            .sortedWith(compareBy<String>({ position[it] ?: Int.MAX_VALUE }, { it.lowercase() }, { it }))
    }

    /** Report order: year, branch, name, register number. */
    val reportOrder: Comparator<BillLine> = compareBy<BillLine>(
        { it.student.year ?: Int.MAX_VALUE },
        { it.student.dept ?: "" },
        { it.student.name.uppercase() },
        { it.student.registerNo ?: "" }
    )

    /**
     * The dates a form reduces: the [ApprovedReduction.reducedDays] days right
     * after the leaving day (see [ApprovedReduction]); a leave across a month end
     * reduces each month by the reduced days that fall in it.
     */
    fun reducedDates(form: ApprovedReduction): List<LocalDate> =
        (1..form.reducedDays).map { form.leaveDate.plusDays(it) }

    private fun rate(
        amount: BigDecimal?, divisor: Long, approved: BigDecimal?,
        what: String, divisorName: String, issues: MutableList<BillIssue>
    ): RateFigure {
        val calculated = if (amount != null && divisor > 0) amount.divide(BigDecimal(divisor), RATE_SCALE, RoundingMode.HALF_UP) else null
        if (amount != null && amount.signum() > 0 && divisor == 0L) {
            issues += BillIssue(Severity.BLOCKING, "ZERO_DIVISOR", "The $what rate cannot be calculated: there are no $divisorName this month.")
        }
        if (approved == null) {
            issues += BillIssue(Severity.BLOCKING, "RATE_NOT_APPROVED", "The approved $what rate is not entered.")
        } else if (approved.signum() < 0) {
            issues += BillIssue(Severity.BLOCKING, "RATE_NEGATIVE", "The approved $what rate is negative.")
        }
        val suggested = calculated?.setScale(0, RoundingMode.HALF_UP)
        // An approved rate may differ from the calculation (that is the office's
        // decision), but the difference is always shown for review.
        if (approved != null && approved.signum() >= 0 && amount != null && calculated != null && suggested != null && approved.compareTo(suggested) != 0) {
            val gap = approved.multiply(BigDecimal(divisor)).subtract(amount).setScale(2, RoundingMode.HALF_UP)
            issues += BillIssue(
                Severity.WARNING, "RATE_DIFFERS_FROM_CALCULATED",
                "The approved $what rate ${approved.stripTrailingZeros().toPlainString()} differs from the calculated " +
                    "${calculated.stripTrailingZeros().toPlainString()} (rounded ${suggested.toPlainString()}): the bills collect " +
                    "${gap.abs().toPlainString()} ${if (gap.signum() < 0) "less" else "more"} than the amount spent."
            )
        }
        return RateFigure(amount = amount, divisor = divisor, calculated = calculated, suggested = suggested, approved = approved)
    }

    private fun money(value: BigDecimal?): BigDecimal = (value ?: BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)

    private fun label(s: BillStudent) = "${s.name} (${s.registerNo ?: "no register number"})"

    private class LineDraft(
        val student: BillStudent, val hostel: Hostel?, val adj: BillAdjustment,
        val admission: Int, val common: Int, val individual: Int, val mess: Int,
        val tokenCounts: List<Int>, val uses: List<ReductionUse>,
        val joinedOn: LocalDate?, val vacatedOn: LocalDate?, val unbilledTokens: Int,
        val haltsApplied: List<Int>
    )
}
