package com.barath.gceshostelserver.service

import com.barath.gceshostelserver.repository.DailyMessStatsRepository
import com.barath.gceshostelserver.repository.StudentTokenHistoryRepository
import org.apache.poi.ss.usermodel.*
import org.apache.poi.ss.util.CellRangeAddress
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.springframework.core.io.ByteArrayResource
import org.springframework.stereotype.Service
import java.io.ByteArrayOutputStream
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private const val HEADER_ROW = 4
private const val COLLEGE_NAME = "Government College of Engineering, Srirangam - Trichy"
private const val ALL = "ALL"
private const val MALE = "MALE"
private const val FEMALE = "FEMALE"

private const val SNO_WIDTH = 6
private const val REGISTER_NO_WIDTH = 18
private const val NAME_WIDTH = 30
private const val YEAR_WIDTH = 7
private const val DEPT_WIDTH = 12
private const val HOSTEL_WIDTH = 11
private const val DATE_WIDTH = 12
private const val DAY_WIDTH = 6
private const val COUNT_WIDTH = 12
private const val MEAL_WIDTH = 11

private val HOSTEL_NAMES = mapOf(
    MALE to "Pothigai (Boys)",
    FEMALE to "Kaveri (Girls)",
    ALL to "Pothigai (Boys) and Kaveri (Girls)"
)

@Service
class ReportService(
    private val studentTokenHistoryRepository: StudentTokenHistoryRepository,
    private val dailyMessStatsRepository: DailyMessStatsRepository
) {

    private val dateFormat = DateTimeFormatter.ofPattern("dd-MM-yyyy", Locale.ENGLISH)
    private val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
    private val stampFormat = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm", Locale.ENGLISH)

    /**
     * Monthly token report (.xlsx), one row per student:
     * S.No | Register No | Name | Year | Department | Hostel | <each token type> | Total,
     * then a Total row. A second sheet totals each type by year and department.
     * Token types are whatever the mess head created; nothing is fixed here.
     *
     * @param gender ALL, MALE or FEMALE; [studyYear] 0 and blank [dept] mean all.
     */
    @JvmOverloads
    fun generateMonthlyTokenReport(year: Int, month: Int, gender: String = ALL, studyYear: Int = 0, dept: String = ""): ByteArrayResource {
        val yearMonth = YearMonth.of(year, month)
        val startDate = yearMonth.atDay(1)
        val endDate = yearMonth.atEndOfMonth()
        val deptFilter = dept.trim()

        val rows = studentTokenHistoryRepository.findMonthlyTokenConsumptionDetailed(startDate, endDate, genderFilter(gender), studyYear, deptFilter)

        class Line(val regNo: String, val name: String, val year: Int, val dept: String, val gender: String) {
            val counts = LinkedHashMap<String, Long>()
        }
        val lines = LinkedHashMap<String, Line>()
        val typeTotals = LinkedHashMap<String, Long>()
        for (r in rows) {
            val id = r.getOrNull(0)?.toString() ?: continue
            val type = (r.getOrNull(6) as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: continue
            val n = (r.getOrNull(7) as? Number)?.toLong() ?: 0L
            val line = lines.getOrPut(id) {
                Line(
                    regNo = r.getOrNull(1)?.toString() ?: "",
                    name = (r.getOrNull(2) as? String) ?: "",
                    year = (r.getOrNull(3) as? Number)?.toInt() ?: 0,
                    dept = (r.getOrNull(4) as? String)?.trim() ?: "",
                    gender = (r.getOrNull(5) as? String)?.uppercase() ?: ""
                )
            }
            line.counts[type] = (line.counts[type] ?: 0L) + n
            typeTotals[type] = (typeTotals[type] ?: 0L) + n
        }
        // Most taken type first, so the common tokens sit next to the names.
        val types = typeTotals.entries.sortedWith(compareByDescending<Map.Entry<String, Long>> { it.value }.thenBy { it.key }).map { it.key }
        val ordered = lines.values.sortedWith(compareBy<Line>({ if (it.year > 0) it.year else Int.MAX_VALUE }, { it.dept }, { it.regNo.ifEmpty { "~" } }, { it.name }))

        val workbook = XSSFWorkbook()
        val st = Styles(workbook)
        val sheet = workbook.createSheet("Token Consumption")
        val headers = listOf("S.No", "Register No", "Name", "Year", "Department", "Hostel") + types + listOf("Total")
        writeHeader(sheet, headers, st.header)

        var r = HEADER_ROW + 1
        ordered.forEachIndexed { i, line ->
            val row = sheet.createRow(r++)
            num(row, 0, (i + 1).toLong(), st.center)
            text(row, 1, line.regNo, st.center)
            text(row, 2, line.name, st.left)
            text(row, 3, yearLabel(line.year), st.center)
            text(row, 4, line.dept, st.center)
            text(row, 5, hostelOf(line.gender), st.center)
            var total = 0L
            types.forEachIndexed { t, type ->
                val n = line.counts[type] ?: 0L
                total += n
                num(row, 6 + t, n, st.center)
            }
            num(row, 6 + types.size, total, st.bold)
        }
        if (ordered.isNotEmpty()) {
            val row = sheet.createRow(r)
            text(row, 0, "Total", st.bold)
            sheet.addMergedRegion(CellRangeAddress(r, r, 0, 5))
            types.forEachIndexed { t, type -> num(row, 6 + t, typeTotals[type] ?: 0L, st.bold) }
            num(row, 6 + types.size, typeTotals.values.sum(), st.bold)
        }

        setColumnWidths(sheet, listOf(SNO_WIDTH, REGISTER_NO_WIDTH, NAME_WIDTH, YEAR_WIDTH, DEPT_WIDTH, HOSTEL_WIDTH) + List(types.size + 1) { COUNT_WIDTH })
        writeTitleBlock(workbook, sheet, headers.size, titleLines(
            "Monthly Token Consumption Report",
            gender,
            "Month: ${yearMonth.format(monthFormat)}    Period: ${startDate.format(dateFormat)} to ${endDate.format(dateFormat)}",
            "Students: ${ordered.size}    Tokens: ${typeTotals.values.sum()}" + filterNote(studyYear, deptFilter)
        ))
        pinRowsAndHeader(sheet)

        // Summary: each token type by year and department.
        val summary = workbook.createSheet("Summary by class")
        val sHeaders = listOf("Year", "Department", "Students") + types + listOf("Total")
        writeHeader(summary, sHeaders, st.header)
        var sr = HEADER_ROW + 1
        ordered.groupBy { it.year to it.dept }.forEach { (key, group) ->
            val row = summary.createRow(sr++)
            text(row, 0, yearLabel(key.first), st.center)
            text(row, 1, key.second, st.center)
            num(row, 2, group.size.toLong(), st.center)
            types.forEachIndexed { t, type -> num(row, 3 + t, group.sumOf { it.counts[type] ?: 0L }, st.center) }
            num(row, 3 + types.size, group.sumOf { it.counts.values.sum() }, st.bold)
        }
        if (ordered.isNotEmpty()) {
            val row = summary.createRow(sr)
            text(row, 0, "Total", st.bold)
            text(row, 1, "", st.bold)
            num(row, 2, ordered.size.toLong(), st.bold)
            types.forEachIndexed { t, type -> num(row, 3 + t, typeTotals[type] ?: 0L, st.bold) }
            num(row, 3 + types.size, typeTotals.values.sum(), st.bold)
        }
        setColumnWidths(summary, listOf(YEAR_WIDTH, DEPT_WIDTH, COUNT_WIDTH) + List(types.size + 1) { COUNT_WIDTH })
        writeTitleBlock(workbook, summary, sHeaders.size, titleLines(
            "Token Summary by Year and Department",
            gender,
            "Month: ${yearMonth.format(monthFormat)}",
            "Students: ${ordered.size}" + filterNote(studyYear, deptFilter)
        ))
        pinRowsAndHeader(summary)

        return write(workbook)
    }

    /**
     * Monthly food count report (.xlsx), one row per day: the meals counted the
     * day before (confirmed choices plus the weekly plan of students who did not
     * confirm), then a Total row.
     *
     * @param gender ALL shows Boys, Girls and Total for each meal; MALE or FEMALE one column.
     * Year and department filters use the per-class counts saved with each day;
     * days saved before those were kept say "Not recorded" and are not totalled.
     */
    @JvmOverloads
    fun generateMonthlyFoodReport(year: Int, month: Int, gender: String = ALL, studyYear: Int = 0, dept: String = ""): ByteArrayResource {
        val yearMonth = YearMonth.of(year, month)
        val startDate = yearMonth.atDay(1)
        val endDate = yearMonth.atEndOfMonth()
        val deptFilter = dept.trim()
        val byClass = studyYear > 0 || deptFilter.isNotEmpty()
        val g = genderFilter(gender)
        val both = g.isEmpty()

        val days = dailyMessStatsRepository.findByDateRange(startDate, endDate).sortedBy { it.date }

        val workbook = XSSFWorkbook()
        val st = Styles(workbook)
        val sheet = workbook.createSheet("Food Stats")
        val meals = listOf("Breakfast", "Lunch", "Dinner")
        val headers = listOf("Date", "Day") +
            (if (both) meals.flatMap { listOf("$it - Boys", "$it - Girls", "$it - Total") } else meals) +
            listOf("Did not confirm")
        writeHeader(sheet, headers, st.header)

        val totals = LongArray(headers.size - 2)
        var counted = 0
        var notRecorded = 0
        var r = HEADER_ROW + 1
        for (entity in days) {
            val row = sheet.createRow(r++)
            row.createCell(0).apply {
                setCellValue(entity.date)
                setCellStyle(st.date)
            }
            text(row, 1, entity.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH), st.center)
            val s = entity.stats
            val values: List<Long?>? = if (byClass) {
                val groups = s.groups
                if (groups == null) null else {
                    val match = groups.filter {
                        (studyYear == 0 || it.year == studyYear) &&
                            (deptFilter.isEmpty() || it.dept.equals(deptFilter, ignoreCase = true))
                    }
                    fun sum(gen: String?, pick: (com.barath.gceshostelserver.data.entity.json.GroupMealStats) -> Int): Long =
                        match.filter { gen == null || it.gender.equals(gen, true) }.sumOf { pick(it).toLong() }
                    val picks = listOf<(com.barath.gceshostelserver.data.entity.json.GroupMealStats) -> Int>({ it.breakfast }, { it.lunch }, { it.dinner })
                    (if (both) picks.flatMap { p -> listOf(sum(MALE, p), sum(FEMALE, p), sum(null, p)) } else picks.map { p -> sum(g, p) }) +
                        sum(if (both) null else g) { it.unverified }
                }
            } else {
                val m = s.male
                val f = s.female
                val unverified: Long? = when {
                    s.groups != null -> s.groups.filter { both || it.gender.equals(g, true) }.sumOf { it.unverified.toLong() }
                    both -> s.unverified.toLong()
                    else -> null // older days kept one figure for both hostels
                }
                if (both) listOf(
                    m.breakfast.total.toLong(), f.breakfast.total.toLong(), (m.breakfast.total + f.breakfast.total).toLong(),
                    m.lunch.total.toLong(), f.lunch.total.toLong(), (m.lunch.total + f.lunch.total).toLong(),
                    m.dinner.total.toLong(), f.dinner.total.toLong(), (m.dinner.total + f.dinner.total).toLong(),
                    unverified
                ) else {
                    val x = if (g == MALE) m else f
                    listOf(x.breakfast.total.toLong(), x.lunch.total.toLong(), x.dinner.total.toLong(), unverified)
                }
            }
            if (values == null) {
                notRecorded++
                text(row, 2, "Not recorded", st.muted)
                if (headers.size > 3) sheet.addMergedRegion(CellRangeAddress(row.rowNum, row.rowNum, 2, headers.size - 1))
                continue
            }
            counted++
            values.forEachIndexed { i, v ->
                if (v == null) text(row, 2 + i, "-", st.center) else {
                    totals[i] += v
                    num(row, 2 + i, v, if (both && i < 9 && i % 3 == 2) st.bold else st.center)
                }
            }
        }
        if (counted > 0) {
            val row = sheet.createRow(r)
            text(row, 0, "Total", st.bold)
            text(row, 1, "", st.bold)
            totals.forEachIndexed { i, v -> num(row, 2 + i, v, st.bold) }
        }

        setColumnWidths(sheet, listOf(DATE_WIDTH, DAY_WIDTH) + List(headers.size - 2) { if (both) MEAL_WIDTH else COUNT_WIDTH })
        val note = if (notRecorded > 0) "    $notRecorded day(s) saved before year/department counts were kept" else ""
        writeTitleBlock(workbook, sheet, headers.size, titleLines(
            "Monthly Food Count Report",
            gender,
            "Month: ${yearMonth.format(monthFormat)}    Period: ${startDate.format(dateFormat)} to ${endDate.format(dateFormat)}",
            "Days recorded: $counted" + filterNote(studyYear, deptFilter) + note
        ))
        pinRowsAndHeader(sheet)
        return write(workbook)
    }

    private class Styles(private val wb: XSSFWorkbook) {
        private fun base() = wb.createCellStyle().apply {
            alignment = HorizontalAlignment.CENTER
            verticalAlignment = VerticalAlignment.CENTER
            borderBottom = BorderStyle.THIN; borderTop = BorderStyle.THIN
            borderLeft = BorderStyle.THIN; borderRight = BorderStyle.THIN
        }
        val header: CellStyle = base().apply {
            setFont(wb.createFont().apply { bold = true; fontHeightInPoints = 11 })
            fillForegroundColor = IndexedColors.GREY_25_PERCENT.index
            fillPattern = FillPatternType.SOLID_FOREGROUND
            wrapText = true
        }
        val center: CellStyle = base()
        val left: CellStyle = base().apply { alignment = HorizontalAlignment.LEFT }
        val bold: CellStyle = base().apply { setFont(wb.createFont().apply { bold = true }) }
        val muted: CellStyle = base().apply { setFont(wb.createFont().apply { italic = true; color = IndexedColors.GREY_50_PERCENT.index }) }
        val date: CellStyle = base().apply { dataFormat = wb.creationHelper.createDataFormat().getFormat("dd-mm-yyyy") }
    }

    private fun writeHeader(sheet: Sheet, headers: List<String>, style: CellStyle) {
        val row = sheet.createRow(HEADER_ROW)
        row.heightInPoints = 30f
        headers.forEachIndexed { i, h -> text(row, i, h, style) }
    }

    private fun text(row: Row, col: Int, value: String, style: CellStyle) {
        row.createCell(col).apply { setCellValue(value); setCellStyle(style) }
    }

    private fun num(row: Row, col: Int, value: Long, style: CellStyle) {
        row.createCell(col).apply { setCellValue(value.toDouble()); setCellStyle(style) }
    }

    private fun yearLabel(year: Int): String = if (year > 0) year.toString() else "-"

    private fun hostelOf(gender: String): String = when (gender) {
        MALE -> "Pothigai"
        FEMALE -> "Kaveri"
        else -> "-"
    }

    private fun filterNote(studyYear: Int, dept: String): String {
        val parts = listOfNotNull(studyYear.takeIf { it > 0 }?.let { "Year $it" }, dept.takeIf { it.isNotEmpty() })
        return if (parts.isEmpty()) "" else "    Showing: ${parts.joinToString(", ")}"
    }

    private fun write(workbook: XSSFWorkbook): ByteArrayResource {
        val out = ByteArrayOutputStream()
        workbook.use { it.write(out) }
        return ByteArrayResource(out.toByteArray())
    }

    private fun genderFilter(gender: String): String = if (gender.uppercase() == ALL) "" else gender.uppercase()

    private fun titleLines(reportName: String, gender: String, monthLine: String, metaLine: String): List<String> = listOf(
        COLLEGE_NAME,
        reportName,
        "Hostel: ${HOSTEL_NAMES.getValue(gender.uppercase())}    $monthLine",
        "Generated: ${LocalDateTime.now().format(stampFormat)}    $metaLine"
    )

    private fun writeTitleBlock(
        workbook: XSSFWorkbook,
        sheet: Sheet,
        columnCount: Int,
        lines: List<String>
    ) {
        val titleStyle = workbook.createCellStyle().apply {
            setFont(workbook.createFont().apply {
                bold = true
                fontHeightInPoints = 14
            })
            alignment = HorizontalAlignment.CENTER
            verticalAlignment = VerticalAlignment.CENTER
        }
        val nameStyle = workbook.createCellStyle().apply {
            setFont(workbook.createFont().apply {
                bold = true
                fontHeightInPoints = 12
            })
            alignment = HorizontalAlignment.CENTER
            verticalAlignment = VerticalAlignment.CENTER
        }
        val metaStyle = workbook.createCellStyle().apply {
            setFont(workbook.createFont().apply {
                fontHeightInPoints = 10
                color = IndexedColors.GREY_50_PERCENT.index
            })
            alignment = HorizontalAlignment.CENTER
            verticalAlignment = VerticalAlignment.CENTER
        }
        val styles = listOf(titleStyle, nameStyle, metaStyle, metaStyle)

        lines.forEachIndexed { index, text ->
            val row = sheet.createRow(index)
            val cell = row.createCell(0)
            cell.setCellValue(text)
            cell.setCellStyle(styles.getOrElse(index) { metaStyle })
            if (columnCount > 1) {
                sheet.addMergedRegion(CellRangeAddress(index, index, 0, columnCount - 1))
            }
        }
        sheet.getRow(0).heightInPoints = 22f
        sheet.getRow(1).heightInPoints = 18f
    }

    private fun pinRowsAndHeader(sheet: Sheet) {
        sheet.createFreezePane(0, HEADER_ROW + 1)
        sheet.repeatingRows = CellRangeAddress(0, HEADER_ROW, -1, -1)
    }

    private fun setColumnWidths(sheet: Sheet, widths: List<Int>) {
        widths.forEachIndexed { index, width -> sheet.setColumnWidth(index, width * 256) }
    }
}
