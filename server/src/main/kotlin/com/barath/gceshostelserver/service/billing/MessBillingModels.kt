package com.barath.gceshostelserver.service.billing

import java.math.BigDecimal
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.YearMonth

// ── Requests ──────────────────────────────────────────────────────────────

/** The figures the office enters for one token type of the month. */
data class TokenChargeRequest(
    val name: String? = null,
    val purchase: BigDecimal? = null,
    val approvedRate: BigDecimal? = null
)

/** The whole month configuration. A null amount or rate means "not entered yet". */
data class BillConfigRequest(
    val version: Long? = null,
    val grocery: BigDecimal? = null,
    val rice: BigDecimal? = null,
    val vegetables: BigDecimal? = null,
    val milk: BigDecimal? = null,
    val gas: BigDecimal? = null,
    val miscellaneous: BigDecimal? = null,
    val breadJam: BigDecimal? = null,
    val guestIncome: BigDecimal? = null,
    val workersSalary: BigDecimal? = null,
    val approvedDailyRate: BigDecimal? = null,
    val approvedSalaryRate: BigDecimal? = null,
    val commonReductionDates: List<String>? = null,
    val tokenCharges: List<TokenChargeRequest>? = null,
    /** Mess halts for chosen groups of students. Null keeps nothing: the whole list is replaced on every save. */
    val messHalts: List<MessHaltRequest>? = null,
    /** Expense items added for this month only. Null keeps the saved list; a list replaces it. */
    val extraExpenses: List<ExtraExpenseRequest>? = null,
    val additionalCharges: List<AdditionalCharge>? = null
)

data class ExtraExpenseRequest(val label: String? = null, val amount: BigDecimal? = null)

data class HaltTargetRequest(val hostel: String? = null, val dept: String? = null, val year: Int? = null)

data class MessHaltRequest(
    val from: String? = null,
    val to: String? = null,
    val reason: String? = null,
    /** Empty or absent: every student. */
    val targets: List<HaltTargetRequest>? = null
)

data class BillAdjustmentRequest(
    /** No longer accepted here: joining and leaving dates belong to the student's hostel stay. */
    val joinedOn: String? = null,
    /** No longer accepted here: joining and leaving dates belong to the student's hostel stay. */
    val vacatedOn: String? = null,
    val previousDues: BigDecimal? = null,
    val remarks: String? = null
)

data class FinalizeRequest(val version: Long? = null)

data class ReopenRequest(val reason: String? = null)


// ── Views ─────────────────────────────────────────────────────────────────

data class PeriodSummary(
    val year: Int,
    val month: Int,
    val status: String,
    val revision: Int,
    val updatedBy: String?,
    val updatedAt: OffsetDateTime?,
    val finalizedBy: String?,
    val finalizedAt: OffsetDateTime?
)

data class TokenChargeView(val name: String, val purchase: BigDecimal?, val approvedRate: BigDecimal?)

data class ConfigView(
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
    val commonReductionDates: List<LocalDate>,
    val tokenCharges: List<TokenChargeView>,
    val messHalts: List<MessHaltView> = emptyList(),
    val extraExpenses: List<ExtraExpense> = emptyList(),
    val additionalCharges: List<AdditionalCharge> = emptyList()
)

data class MessHaltView(
    val from: LocalDate,
    val to: LocalDate,
    val reason: String,
    val targets: List<HaltTarget>,
    /** Who it applies to, in words, for example "year 3 ECE, year 2". */
    val appliesTo: String,
    /** Students billed this month that it applies to. */
    val students: Int = 0
)

data class RateView(
    val amount: BigDecimal?,
    val divisor: Long,
    val calculated: BigDecimal?,
    val suggested: BigDecimal?,
    val approved: BigDecimal?
)

/**
 * One token type of the month, as the mess head set it up in the weekly menu:
 * when it is served, whether it is halted now, how many were consumed this
 * month, and its rate.
 */
data class TokenView(
    val name: String,
    val consumed: Long,
    /** Current weekly menu slots, for example "Monday dinner". Empty when the token is no longer on the menu. */
    val servedOn: List<String>,
    val halted: Boolean,
    val rate: RateView
)

data class IssueView(val severity: Severity, val code: String, val message: String, val studentId: String?)

data class ExcludedView(val studentId: String, val registerNo: String?, val name: String, val reason: String)

data class LineTokenView(val name: String, val count: Int, val amount: BigDecimal)

data class LineView(
    val studentId: String,
    val hostel: String,
    val serialNo: Int,
    val registerNo: String?,
    val name: String,
    val dept: String?,
    val year: Int?,
    val roomNumber: String?,
    val monthDays: Int,
    val admissionDays: Int,
    val commonDays: Int,
    val reductionDays: Int,
    val messDays: Int,
    val messAmount: BigDecimal,
    /** One entry per token type of the month, in the same order as [BillMonthView.tokens]. */
    val tokens: List<LineTokenView>,
    val salaryAmount: BigDecimal,
    val salaryApplies: Boolean,
    val currentAmount: BigDecimal,
    val previousDues: BigDecimal,
    val totalAmount: BigDecimal,
    /** First day in the hostel, when the student was not there on the 1st. */
    val joinedOn: LocalDate?,
    /** Last day in the hostel, when the student was not there at the end of the month. */
    val vacatedOn: LocalDate?,
    val remarks: String?,
    val reductions: List<ReductionUse>,
    /** The hostel stays behind this line's days. */
    val stays: List<StayPeriod> = emptyList(),
    /** False when the student's account has been removed. */
    val accountActive: Boolean = true,
    /** Tokens dated outside the stays, not billed. */
    val unbilledTokens: Int = 0,
    /** The month's mess halts that apply to this student, as positions in [ConfigView.messHalts]. */
    val haltsApplied: List<Int> = emptyList(),
    val additionalAmount: BigDecimal = BigDecimal.ZERO
)

/** A student whose bill would differ if a finalized month were calculated again today. */
data class LineChangeView(
    val studentId: String,
    val registerNo: String?,
    val name: String,
    val changes: List<String>,
    val finalizedTotal: java.math.BigDecimal?,
    val liveTotal: java.math.BigDecimal?
)

data class BillMonthView(
    val year: Int,
    val month: Int,
    val monthDays: Int,
    val status: String,
    /** False while nothing has been saved for the month. */
    val saved: Boolean,
    val revision: Int,
    val version: Long?,
    val config: ConfigView,
    val totalExpense: BigDecimal?,
    val netExpense: BigDecimal?,
    /** "daily" and "salary". Token rates are in [tokens]. */
    val rates: Map<String, RateView>,
    val tokens: List<TokenView>,
    val issues: List<IssueView>,
    val totals: Map<String, Any?>,
    val lines: List<LineView>,
    val excluded: List<ExcludedView>,
    val updatedBy: String?,
    val updatedAt: OffsetDateTime?,
    val finalizedBy: String?,
    val finalizedAt: OffsetDateTime?,
    /** Finalized months only: students whose figures differ in today's records. */
    val changesSinceFinalization: List<LineChangeView> = emptyList(),
    /** Finalized months only: what would block finalizing again with today's records. */
    val liveBlocking: List<IssueView> = emptyList(),
    val balancesUploaded: Boolean = false,
    val balanceUpload: BalanceUploadSummary? = null
)

data class SkippedBalance(val row: Int, val number: String, val reason: String)
data class BalanceUploadSummary(
    val updated: Int,
    val skipped: List<SkippedBalance>,
    val missing: List<String>
)

data class AuditEntry(
    val actorId: String,
    val actorName: String?,
    val action: String,
    val detail: Map<String, Any?>,
    val at: OffsetDateTime?
)

/** A token type as printed in a report: its name and approved rate. */
data class ReportToken(val name: String, val rate: BigDecimal)

/** One hostel's report, built from the same [BillMonthView] the office reviews. */
data class BillReport(
    val month: YearMonth,
    val hostel: Hostel,
    val finalized: Boolean,
    val revision: Int,
    val dailyRate: BigDecimal,
    val salaryRate: BigDecimal,
    val tokens: List<ReportToken>,
    val lines: List<LineView>,
    val view: BillMonthView
)
