package com.barath.gceshostelserver.service.billing

import java.math.BigDecimal
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The kind of value a column holds; the Excel file writes numbers as numbers and identifiers as text. */
enum class ColumnKind { TEXT, NUMBER }

/**
 * One column of the official student-wise mess bill (reference pages 17 to 21).
 * PDF and Excel are drawn from this single list, so both show the same values.
 */
data class BillColumn(
    val key: String,
    val label: String,
    val pdfWidth: Float,
    val vertical: Boolean,
    val kind: ColumnKind,
    /** Text as printed: blank where the reference leaves the cell empty. */
    val display: (LineView) -> String,
    /** Value for Excel; null leaves the cell empty. */
    val value: (LineView) -> Any?,
    /** Totalled at the foot of the Excel sheet. */
    val summed: Boolean = false,
    /** One of the amounts that make up "Mess Bill for <month>". */
    val partOfCurrent: Boolean = false
)

object MessBillReportColumns {

    private val dotDate = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.ENGLISH)
    private val monthShort = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)
    private val monthLong = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

    fun title(report: BillReport): List<String> = listOf(
        "GOVERNMENT COLLEGE OF ENGINEERING SRIRANGAM",
        "TRICHY-12.",
        "${report.hostel.reportName} MESS BILL FOR THE MONTH OF ${report.month.format(monthLong).uppercase(Locale.ENGLISH)}"
    )

    /** Shown under the title until the month is finalized, so a draft is never mistaken for the official bill. */
    fun draftNote(report: BillReport): String? =
        if (report.finalized) null else "DRAFT - NOT FINAL. Figures can change until the office finalizes this month."

    /**
     * The mess halts behind this hostel's common reduction column, for example
     * "Mess halts (direct reduction): 10.12.2026 to 12.12.2026 year 3 ECE (Symposium)".
     * Only halts that apply to a student in this report are listed.
     */
    fun haltNote(report: BillReport): String? {
        val used = report.lines.flatMap { it.haltsApplied }.toSet()
        val halts = report.view.config.messHalts.filterIndexed { i, _ -> i in used }
        if (halts.isEmpty()) return null
        fun d(x: java.time.LocalDate) = "%02d.%02d.%d".format(x.dayOfMonth, x.monthValue, x.year)
        return "Mess halts (direct reduction): " + halts.joinToString("; ") { h ->
            (if (h.from == h.to) d(h.from) else "${d(h.from)} to ${d(h.to)}") + " ${h.appliesTo} (${h.reason})"
        }
    }

    /** Widest table that fits an A4 page with its margins. */
    private const val MAX_TABLE_WIDTH = 560f

    /**
     * The report's columns. The two token columns (count and cost) repeat for
     * every token type of the month, in the month's token order, so a token the
     * mess head adds to the menu gets its own columns. With Egg and Chicken the
     * layout is the reference's; with more types every column is narrowed to fit.
     */
    fun columns(report: BillReport): List<BillColumn> {
        val mon = report.month.format(monthShort) + "."
        val year = report.month.year
        val tokenColumns = report.tokens.flatMapIndexed { i, t ->
            fun line(l: LineView) = l.tokens.getOrNull(i)?.takeIf { it.name == t.name }
                ?: l.tokens.firstOrNull { it.name == t.name }
            listOf(
                col("tokenCount:$i", "Total No of ${t.name}", 16f, true, ColumnKind.NUMBER,
                    { blankIfZero(line(it)?.count ?: 0) }, { line(it)?.count?.takeIf { c -> c != 0 } }, summed = true),
                col("tokenAmount:$i", "Total ${t.name} Cost @Rs.${rupees(t.rate)}/-", 22f, true, ColumnKind.NUMBER,
                    { rupees(line(it)?.amount ?: BigDecimal.ZERO) }, { line(it)?.amount ?: BigDecimal.ZERO }, summed = true, partOfCurrent = true)
            )
        }
        val all = listOf(
            col("sno", "S. No.", 18f, false, ColumnKind.NUMBER, { it.serialNo.toString() }, { it.serialNo }),
            col("room", "Room No.", 28f, false, ColumnKind.TEXT, { it.roomNumber.orEmpty() }, { it.roomNumber }),
            col("reg", "REGISTER NO.", 54f, false, ColumnKind.TEXT, { it.registerNo.orEmpty() }, { it.registerNo }),
            col("name", "NAME OF THE STUDENT", 110f, false, ColumnKind.TEXT, ::nameCell, ::nameCell),
            col("branch", "BRANCH", 26f, true, ColumnKind.TEXT, { it.dept.orEmpty() }, { it.dept }),
            col("year", "YEAR", 16f, true, ColumnKind.TEXT, { roman(it.year) }, { roman(it.year).ifEmpty { null } }),
            col("monthDays", "$mon Month Days", 18f, true, ColumnKind.NUMBER, { it.monthDays.toString() }, { it.monthDays }),
            col("admission", "As Per Admission Red.", 16f, true, ColumnKind.NUMBER, { blankIfZero(it.admissionDays) }, { it.admissionDays.takeIf { d -> d != 0 } }),
            col("common", "Common Red.", 16f, true, ColumnKind.NUMBER, { blankIfZero(it.commonDays) }, { it.commonDays.takeIf { d -> d != 0 } }),
            col("reduction", "$mon Red. Days", 18f, true, ColumnKind.NUMBER, { blankIfZero(it.reductionDays) }, { it.reductionDays.takeIf { d -> d != 0 } }),
            col("messDays", "$mon month Mess Days", 20f, true, ColumnKind.NUMBER, { it.messDays.toString() }, { it.messDays }, summed = true),
            col("messAmount", "Mess bill @ Rs.${rupees(report.dailyRate)}/-", 30f, true, ColumnKind.NUMBER, { rupees(it.messAmount) }, { it.messAmount },
                summed = true, partOfCurrent = true)
        ) + tokenColumns + listOf(
            col("salary", "Mess Workers Salary Rs.${rupees(report.salaryRate)}/-", 22f, true, ColumnKind.NUMBER,
                { if (it.salaryApplies) rupees(it.salaryAmount) else "" }, { if (it.salaryApplies) it.salaryAmount else null },
                summed = true, partOfCurrent = true),
        ) + (if (report.lines.any { it.additionalAmount.signum() > 0 }) listOf(
            col("additional", "Additional Charges", 24f, true, ColumnKind.NUMBER,
                { rupees(it.additionalAmount) }, { it.additionalAmount }, summed = true, partOfCurrent = true)
        ) else emptyList()) + listOf(
            col("current", "Mess Bill for $mon $year", 30f, true, ColumnKind.NUMBER, { rupees(it.currentAmount) }, { it.currentAmount }, summed = true),
            col("previous", "Previous Dues", 28f, true, ColumnKind.NUMBER, { rupees(it.previousDues) }, { it.previousDues }, summed = true),
            col("total", "Total Amt. Rs.", 34f, false, ColumnKind.NUMBER, { rupees(it.totalAmount) }, { it.totalAmount }, summed = true)
        )
        val width = all.sumOf { it.pdfWidth.toDouble() }.toFloat()
        if (width <= MAX_TABLE_WIDTH) return all
        val scale = MAX_TABLE_WIDTH / width
        return all.map { it.copy(pdfWidth = it.pdfWidth * scale) }
    }

    /** Rows shaded grey in the reference: students who have vacated by the end of the month. */
    fun shaded(report: BillReport, line: LineView): Boolean =
        line.vacatedOn != null && !line.vacatedOn.isAfter(report.month.atEndOfMonth())

    fun nameCell(line: LineView): String =
        line.vacatedOn?.let { "${line.name} Vacated on ${it.format(dotDate)}" } ?: line.name

    fun roman(year: Int?): String = when (year) {
        1 -> "I"; 2 -> "II"; 3 -> "III"; 4 -> "IV"; 5 -> "V"
        null -> ""
        else -> year.toString()
    }

    /** Whole rupees print without decimals, as in the reference; anything else keeps its paise. */
    fun rupees(v: BigDecimal): String {
        val s = v.stripTrailingZeros()
        return if (s.scale() <= 0) s.toBigInteger().toString() else v.setScale(2).toPlainString()
    }

    private fun blankIfZero(v: Int) = if (v == 0) "" else v.toString()

    private fun col(
        key: String, label: String, width: Float, vertical: Boolean, kind: ColumnKind,
        display: (LineView) -> String, value: (LineView) -> Any?,
        summed: Boolean = false, partOfCurrent: Boolean = false
    ) = BillColumn(key, label, width, vertical, kind, display, value, summed, partOfCurrent)
}
