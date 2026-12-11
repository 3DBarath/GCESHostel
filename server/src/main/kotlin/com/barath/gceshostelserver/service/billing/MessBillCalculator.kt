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
    val createdAt: LocalDate?,
    /** The room at the start of the month, when the student moved during it. */
    val roomMovedFrom: String? = null,
    val roomMovedOn: LocalDate? = null
)

/** An approved MessReduction request, already matched to a central student. */
data class ApprovedReduction(
    val formId: Long,
    val studentId: String,
    val leaveDate: LocalDate,
    val lastLeaveDate: LocalDate,
    val reducedDays: Long,
    /** Days Mess Reduction's own office report shows for this request (leave to arrival date), when it can be worked out. */
    val mrReportDays: Long? = null
)

/** Per-student values the office decides for one month. */
data class BillAdjustment(
    val joinedOn: LocalDate? = null,
    val vacatedOn: LocalDate? = null,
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
    val tokenCharges: List<TokenCharge> = emptyList()
) {
    fun charge(name: String): TokenCharge? = tokenCharges.firstOrNull { it.name == name }
}

data class BillInput(
    val config: BillConfig,
    val students: List<BillStudent>,
    /** studentId -> tokenName -> count of archived (consumed) tokens in the month */
    val tokenCounts: Map<String, Map<String, Int>>,
    /** studentId -> tokenName -> dates of those tokens in the month */
    val tokenDates: Map<String, Map<String, List<LocalDate>>>,
    val reductions: List<ApprovedReduction>,
    val adjustments: Map<String, BillAdjustment>,
    /** Approved forms touching the month that could not be matched to a central student. */
    val unmatchedReductions: List<String>,
    /** Requests that touch the month but are still waiting for a decision. */
    val pendingReductions: Int,
    /** Token names in weekly-menu order (day, then meal), as the mess head arranged them. */
    val menuOrder: List<String> = emptyList()
)

enum class Severity { BLOCKING, WARNING }

data class BillIssue(val severity: Severity, val code: String, val message: String, val studentId: String? = null)

/** How one MessReduction form contributed to this month. */
data class ReductionUse(
    val formId: Long,
    val leaveDate: LocalDate,
    val lastLeaveDate: LocalDate,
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
    val salaryApplies: Boolean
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
 *   mess bill      = mess days x approved daily rate
 *   token cost     = consumed tokens of a type x that type's approved rate,
 *                    for every token type of the month (for example Egg and Chicken)
 *   workers salary = approved salary share, for students with at least one mess day
 *   current bill   = mess bill + every token cost + workers salary
 *   total          = current bill + previous dues
 *
 * Every day of the month falls in exactly one class, in this order, so no day is
 * reduced twice: common reduction date, before the joining date (admission
 * reduction), approved MessReduction leave or after the vacating date
 * (individual reduction), otherwise a mess day.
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

        val tokenTypes = tokenTypes(input)
        val reductionsByStudent = input.reductions.groupBy { it.studentId }
        val excluded = mutableListOf<Pair<BillStudent, String>>()
        val lineDrafts = mutableListOf<LineDraft>()

        for (student in input.students) {
            if (student.createdAt != null && student.createdAt.isAfter(last)) {
                excluded += student to "Record created on ${student.createdAt}, after the month ended."
                continue
            }
            val adj = input.adjustments[student.studentId] ?: BillAdjustment()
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
            if (student.createdAt != null && !student.createdAt.isBefore(first) && adj.joinedOn == null) {
                issues += BillIssue(
                    Severity.WARNING, "CREATED_IN_MONTH",
                    "${label(student)} was added on ${student.createdAt}. Set the joining date if they joined the hostel this month.",
                    student.studentId
                )
            }
            adj.joinedOn?.let {
                if (it.isAfter(last)) issues += BillIssue(Severity.BLOCKING, "JOINED_AFTER_MONTH", "${label(student)} joins on $it, after this month. Remove the joining date or the student is billed nothing.", student.studentId)
            }
            adj.vacatedOn?.let {
                if (it.isBefore(first)) issues += BillIssue(Severity.WARNING, "VACATED_BEFORE_MONTH", "${label(student)} vacated on $it, before this month.", student.studentId)
            }

            // Individual reduction dates from approved MessReduction forms.
            val reduced = sortedSetOf<LocalDate>()
            val uses = mutableListOf<ReductionUse>()
            val studentForms = reductionsByStudent[student.studentId].orEmpty().sortedBy { it.leaveDate }
            for (form in studentForms) {
                val dates = reducedDates(form)
                val span = daysBetween(form.leaveDate, form.lastLeaveDate)
                if (form.reducedDays <= 0 || form.reducedDays > span) {
                    issues += BillIssue(
                        Severity.WARNING, "REDUCTION_DAYS_MISMATCH",
                        "Reduction #${form.formId} of ${label(student)} approves ${form.reducedDays} days for a $span-day leave; only the leave dates are used.",
                        student.studentId
                    )
                }
                if (form.mrReportDays != null && form.mrReportDays != form.reducedDays) {
                    issues += BillIssue(
                        Severity.WARNING, "MR_REPORT_DIFFERS",
                        "Reduction #${form.formId} of ${label(student)}: Mess Reduction's office report counts ${form.mrReportDays} days (leave to arrival), the approved request has ${form.reducedDays}. The bill uses the approved ${form.reducedDays}.",
                        student.studentId
                    )
                }
                val inMonth = dates.filter { !it.isBefore(first) && !it.isAfter(last) }
                if (inMonth.any { it in reduced }) {
                    issues += BillIssue(
                        Severity.WARNING, "REDUCTION_OVERLAP",
                        "Reduction #${form.formId} of ${label(student)} overlaps another approved reduction; overlapping days are counted once.",
                        student.studentId
                    )
                }
                if (form.leaveDate.isBefore(first) || form.lastLeaveDate.isAfter(last)) {
                    issues += BillIssue(
                        Severity.WARNING, "REDUCTION_SPANS_MONTHS",
                        "Reduction #${form.formId} of ${label(student)} (${form.leaveDate} to ${form.lastLeaveDate}) spans months; ${inMonth.size} of its ${dates.size} reduced days fall in this month.",
                        student.studentId
                    )
                }
                reduced.addAll(inMonth)
                uses += ReductionUse(form.formId, form.leaveDate, form.lastLeaveDate, form.reducedDays, dates.firstOrNull(), inMonth.size)
            }

            var admission = 0
            var common = 0
            var individual = 0
            var mess = 0
            var day = first
            while (!day.isAfter(last)) {
                when {
                    day in commonDates -> common++
                    adj.joinedOn != null && day.isBefore(adj.joinedOn) -> admission++
                    day in reduced || (adj.vacatedOn != null && day.isAfter(adj.vacatedOn)) -> individual++
                    else -> mess++
                }
                day = day.plusDays(1)
            }

            val counts = input.tokenCounts[student.studentId].orEmpty()
            val tokenCounts = tokenTypes.map { counts[it] ?: 0 }

            // Tokens dated on a day the student is not charged for: billed as consumed, flagged for review.
            val offDays = input.tokenDates[student.studentId].orEmpty()
                .values.flatten()
                .count { d ->
                    d in reduced || (adj.joinedOn != null && d.isBefore(adj.joinedOn)) ||
                        (adj.vacatedOn != null && d.isAfter(adj.vacatedOn))
                }
            if (offDays > 0) {
                issues += BillIssue(
                    Severity.WARNING, "TOKENS_ON_REDUCED_DAYS",
                    "${label(student)} has " + (if (offDays == 1) "1 token on a day that is reduced; it is billed because it was booked and not cancelled."
                        else "$offDays tokens on days that are reduced; they are billed because they were booked and not cancelled."),
                    student.studentId
                )
            }

            lineDrafts += LineDraft(student, hostel, adj, admission, common, individual, mess, tokenCounts, uses)
        }

        // Divisors come from the same lines that are billed.
        val totalMessDays = lineDrafts.sumOf { it.mess.toLong() }
        val salaryStudents = lineDrafts.count { it.mess > 0 }.toLong()

        val expenseParts = listOf(cfg.grocery, cfg.rice, cfg.vegetables, cfg.milk, cfg.gas, cfg.miscellaneous, cfg.breadJam)
        val totalExpense = if (expenseParts.all { it != null }) expenseParts.sumOf { it!! }.setScale(2) else null
        val netExpense = if (totalExpense != null && cfg.guestIncome != null) totalExpense.subtract(cfg.guestIncome).setScale(2) else null

        (
            listOf(
                "Grocery" to cfg.grocery, "Rice" to cfg.rice, "Vegetables" to cfg.vegetables, "Milk" to cfg.milk,
                "Gas" to cfg.gas, "Miscellaneous" to cfg.miscellaneous, "Bread and jam" to cfg.breadJam,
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
                Severity.WARNING, "REDUCTION_UNMATCHED",
                "Approved reductions for register numbers ${input.unmatchedReductions.distinct().joinToString(", ")} do not match any student billed this month and are not applied."
            )
        }
        if (input.pendingReductions > 0) {
            issues += BillIssue(
                Severity.WARNING, "REDUCTIONS_PENDING",
                if (input.pendingReductions == 1) "1 mess reduction request for this month is still waiting for approval and is not included."
                else "${input.pendingReductions} mess reduction requests for this month are still waiting for approval and are not included."
            )
        }

        val lines = lineDrafts.map { d ->
            val messAmount = money(daily.approved?.multiply(BigDecimal(d.mess)))
            val lineTokens = tokens.mapIndexed { i, t ->
                LineToken(t.name, d.tokenCounts[i], money(t.rate.approved?.multiply(BigDecimal(d.tokenCounts[i]))))
            }
            val salaryApplies = d.mess > 0
            val salaryAmount = if (salaryApplies) money(salary.approved) else ZERO
            val current = lineTokens.fold(messAmount + salaryAmount) { sum, t -> sum + t.amount }
            val previous = d.adj.previousDues.setScale(2, RoundingMode.HALF_UP)
            BillLine(
                student = d.student, hostel = d.hostel, monthDays = monthDays,
                admissionDays = d.admission, commonDays = d.common, reductionDays = d.individual, messDays = d.mess,
                messAmount = messAmount, tokens = lineTokens,
                salaryAmount = salaryAmount, currentAmount = current, previousDues = previous,
                totalAmount = current + previous, adjustment = d.adj, reductionsUsed = d.uses,
                salaryApplies = salaryApplies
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
        val consumed = input.tokenCounts.values.flatMap { byName -> byName.filterValues { it > 0 }.keys }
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
     * The dates a form reduces. MessReduction approves (leave days - its holiday
     * deduction) days for the leave from [ApprovedReduction.leaveDate] to
     * [ApprovedReduction.lastLeaveDate], inclusive; the deducted days are the
     * first days of the leave, so the reduced dates are the last
     * [ApprovedReduction.reducedDays] days of the leave.
     */
    fun reducedDates(form: ApprovedReduction): List<LocalDate> {
        val span = daysBetween(form.leaveDate, form.lastLeaveDate)
        val count = form.reducedDays.coerceIn(0, span)
        val start = form.lastLeaveDate.minusDays(count - 1)
        return (0 until count).map { start.plusDays(it) }
    }

    private fun daysBetween(from: LocalDate, to: LocalDate): Long =
        if (to.isBefore(from)) 0 else java.time.temporal.ChronoUnit.DAYS.between(from, to) + 1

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
        val tokenCounts: List<Int>, val uses: List<ReductionUse>
    )
}
