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
import java.util.Locale

private const val HEADER_ROW = 4
private const val COLLEGE_NAME = "Government College of Engineering, Srirangam - Trichy"
private const val ALL = "ALL"
private const val MALE = "MALE"
private const val FEMALE = "FEMALE"

private const val REGISTER_NO_WIDTH = 18
private const val NAME_WIDTH = 30
private const val DATE_WIDTH = 14
private const val COUNT_WIDTH = 12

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
     * Generates a monthly token consumption report as an Excel (.xlsx) byte array.
     *
     * Columns: Register No | Name | [token1] | [token2] | ... | Total
     * Duplicate token names are disambiguated (e.g., "Egg", "Chicken", "Egg2").
     *
     * @param gender ALL, MALE or FEMALE. ALL reports every student.
     */
    fun generateMonthlyTokenReport(year: Int, month: Int, gender: String = ALL): ByteArrayResource {
        val yearMonth = YearMonth.of(year, month)
        val startDate = yearMonth.atDay(1)
        val endDate = yearMonth.atEndOfMonth()

        val consumptionRows = studentTokenHistoryRepository.findMonthlyTokenConsumption(startDate, endDate, genderFilter(gender))
        val rawTokenNames = studentTokenHistoryRepository.findDistinctTokenNamesInRange(startDate, endDate, genderFilter(gender))

        // Handle duplicate token names: first occurrence keeps original, duplicates get numbered
        val seenCount = mutableMapOf<String, Int>()
        val rawToHeader = mutableMapOf<String, String>()
        val headerToRaw = mutableMapOf<String, String>()
        val columnHeaders = mutableListOf<String>()

        for (name in rawTokenNames) {
            val c = seenCount.getOrDefault(name, 0) + 1
            seenCount[name] = c
            val header = if (c == 1) name else "$name$c"
            rawToHeader[name] = header
            headerToRaw[header] = name
            columnHeaders.add(header)
        }

        // Group consumption data by student
        val studentData = mutableMapOf<String, Pair<String, MutableMap<String, Long>>>()
        val studentOrder = mutableListOf<String>()

        for (row in consumptionRows) {
            if (row.size < 4) continue
            val regNo = row.getOrNull(0)?.toString() ?: continue
            val studentName = (row[1] as? String) ?: ""
            val tokenName = (row[2] as? String) ?: continue
            val count = (row[3] as? Number)?.toLong() ?: 0L

            val existing = studentData[regNo]
            if (existing != null) {
                existing.second[tokenName] = count
            } else {
                studentOrder.add(regNo)
                studentData[regNo] = studentName to mutableMapOf(tokenName to count)
            }
        }

        val workbook = XSSFWorkbook()
        val sheet = workbook.createSheet("Token Consumption")

        val headerStyle = createHeaderStyle(workbook)
        val dataStyle = workbook.createCellStyle()
        dataStyle.setAlignment(HorizontalAlignment.CENTER)
        dataStyle.setVerticalAlignment(VerticalAlignment.CENTER)
        dataStyle.setWrapText(false)

        val totalFont = workbook.createFont()
        totalFont.setBold(true)
        val totalStyle = workbook.createCellStyle()
        totalStyle.setAlignment(HorizontalAlignment.CENTER)
        totalStyle.setVerticalAlignment(VerticalAlignment.CENTER)
        totalStyle.setFont(totalFont)

        val headerRow = sheet.createRow(HEADER_ROW)
        val headerCells = listOf("Register No", "Name") + columnHeaders + listOf("Total")
        headerCells.forEachIndexed { index, header ->
            val cell = headerRow.createCell(index)
            cell.setCellValue(header)
            cell.setCellStyle(headerStyle)
        }

        var rowNum = HEADER_ROW + 1
        for (regNo in studentOrder) {
            val (studentName, tokenCounts) = studentData[regNo] ?: continue
            val row = sheet.createRow(rowNum)

            val regNoCell = row.createCell(0)
            regNoCell.setCellValue(regNo)
            regNoCell.setCellStyle(dataStyle)

            val nameCell = row.createCell(1)
            nameCell.setCellValue(studentName)
            nameCell.setCellStyle(dataStyle)

            var total = 0L
            for ((colIndex, header) in columnHeaders.withIndex()) {
                val rawName = headerToRaw[header] ?: header
                val count = tokenCounts[rawName] ?: 0L
                total += count
                val cell = row.createCell(colIndex + 2)
                cell.setCellValue(count.toDouble())
                cell.setCellStyle(dataStyle)
            }

            val totalCell = row.createCell(columnHeaders.size + 2)
            totalCell.setCellValue(total.toDouble())
            totalCell.setCellStyle(totalStyle)

            rowNum++
        }

        setColumnWidths(sheet, listOf(REGISTER_NO_WIDTH, NAME_WIDTH) + List(columnHeaders.size + 1) { COUNT_WIDTH })
        writeTitleBlock(workbook, sheet, headerCells.size, titleLines(
            "Monthly Token Consumption Report",
            gender,
            "Month: ${yearMonth.format(monthFormat)}    Period: ${startDate.format(dateFormat)} to ${endDate.format(dateFormat)}",
            "Students: ${studentOrder.size}    Token types: ${columnHeaders.size}"
        ))
        pinRowsAndHeader(sheet)

        val outputStream = ByteArrayOutputStream()
        workbook.use { it.write(outputStream) }
        return ByteArrayResource(outputStream.toByteArray())
    }

    /**
     * Generates a monthly food statistics report as an Excel (.xlsx) byte array.
     *
     * @param gender ALL, MALE or FEMALE. A single gender drops the other gender
     * columns and the per-meal totals.
     */
    fun generateMonthlyFoodReport(year: Int, month: Int, gender: String = ALL): ByteArrayResource {
        val yearMonth = YearMonth.of(year, month)
        val startDate = yearMonth.atDay(1)
        val endDate = yearMonth.atEndOfMonth()

        val statsEntities = dailyMessStatsRepository.findByDateRange(startDate, endDate)
        val singleGender = genderFilter(gender).isNotEmpty()

        val workbook = XSSFWorkbook()
        val sheet = workbook.createSheet("Food Stats")

        val headerStyle = createHeaderStyle(workbook)
        val dataStyle = workbook.createCellStyle()
        dataStyle.setAlignment(HorizontalAlignment.CENTER)
        dataStyle.setVerticalAlignment(VerticalAlignment.CENTER)

        val totalFont = workbook.createFont()
        totalFont.setBold(true)
        val totalStyle = workbook.createCellStyle()
        totalStyle.setAlignment(HorizontalAlignment.CENTER)
        totalStyle.setVerticalAlignment(VerticalAlignment.CENTER)
        totalStyle.setFont(totalFont)

        // Header row
        val headers = if (singleGender) {
            listOf("Date", "Bkf", "Ln", "Dnr", "Unverified")
        } else {
            listOf(
                "Date", "Bkf(M)", "Bkf(F)", "Bkf(Total)",
                "Ln(M)", "Ln(F)", "Ln(Total)",
                "Dnr(M)", "Dnr(F)", "Dnr(Total)",
                "Unverified"
            )
        }
        val headerRow = sheet.createRow(HEADER_ROW)
        headers.forEachIndexed { index, header ->
            val cell = headerRow.createCell(index)
            cell.setCellValue(header)
            cell.setCellStyle(headerStyle)
        }

        val totals = LongArray(headers.size - 1) // exclude Date column

        var rowNum = HEADER_ROW + 1
        for (entity in statsEntities) {
            val row = sheet.createRow(rowNum)
            val s = entity.stats
            val m = s.male
            val f = s.female

            row.createCell(0).setCellValue(entity.date.toString())
            row.createCell(0).setCellStyle(dataStyle)

            val values = if (singleGender) {
                val genderStats = if (genderFilter(gender) == MALE) m else f
                longArrayOf(
                    genderStats.breakfast.total.toLong(),
                    genderStats.lunch.total.toLong(),
                    genderStats.dinner.total.toLong(),
                    s.unverified.toLong()
                )
            } else {
                longArrayOf(
                    m.breakfast.total.toLong(), f.breakfast.total.toLong(),
                    (m.breakfast.total + f.breakfast.total).toLong(),
                    m.lunch.total.toLong(), f.lunch.total.toLong(),
                    (m.lunch.total + f.lunch.total).toLong(),
                    m.dinner.total.toLong(), f.dinner.total.toLong(),
                    (m.dinner.total + f.dinner.total).toLong(),
                    s.unverified.toLong()
                )
            }

            values.forEachIndexed { index, value ->
                totals[index] += value
                val cell = row.createCell(index + 1)
                cell.setCellValue(value.toDouble())
                cell.setCellStyle(dataStyle)
            }

            rowNum++
        }

        // Total row at bottom
        if (statsEntities.isNotEmpty()) {
            val totalRow = sheet.createRow(rowNum)
            totalRow.createCell(0).setCellValue("Total")
            totalRow.createCell(0).setCellStyle(totalStyle)

            totals.forEachIndexed { index, total ->
                val cell = totalRow.createCell(index + 1)
                cell.setCellValue(total.toDouble())
                cell.setCellStyle(totalStyle)
            }
        }

        setColumnWidths(sheet, listOf(DATE_WIDTH) + List(headers.size - 1) { COUNT_WIDTH })
        writeTitleBlock(workbook, sheet, headers.size, titleLines(
            "Monthly Food Statistics Report",
            gender,
            "Month: ${yearMonth.format(monthFormat)}    Period: ${startDate.format(dateFormat)} to ${endDate.format(dateFormat)}",
            "Days recorded: ${statsEntities.size}"
        ))
        pinRowsAndHeader(sheet)

        val outputStream = ByteArrayOutputStream()
        workbook.use { it.write(outputStream) }
        return ByteArrayResource(outputStream.toByteArray())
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

    private fun createHeaderStyle(workbook: XSSFWorkbook): CellStyle {
        val font = workbook.createFont()
        font.setBold(true)
        font.fontHeightInPoints = 11

        val style = workbook.createCellStyle()
        style.setFont(font)
        style.setAlignment(HorizontalAlignment.CENTER)
        style.setVerticalAlignment(VerticalAlignment.CENTER)
        style.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.index)
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND)
        return style
    }

    private fun setColumnWidths(sheet: Sheet, widths: List<Int>) {
        widths.forEachIndexed { index, width -> sheet.setColumnWidth(index, width * 256) }
    }
}
