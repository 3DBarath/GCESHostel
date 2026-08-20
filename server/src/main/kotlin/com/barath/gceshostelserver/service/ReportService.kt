package com.barath.gceshostelserver.service

import com.barath.gceshostelserver.repository.DailyMessStatsRepository
import com.barath.gceshostelserver.repository.StudentTokenHistoryRepository
import org.apache.poi.ss.usermodel.*
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.springframework.core.io.ByteArrayResource
import org.springframework.stereotype.Service
import java.io.ByteArrayOutputStream
import java.time.YearMonth

@Service
class ReportService(
    private val studentTokenHistoryRepository: StudentTokenHistoryRepository,
    private val dailyMessStatsRepository: DailyMessStatsRepository
) {

    /**
     * Generates a monthly token consumption report as an Excel (.xlsx) byte array.
     *
     * Columns: Register No | Name | [token1] | [token2] | ... | Total
     * Duplicate token names are disambiguated (e.g., "Egg", "Chicken", "Egg2").
     */
    fun generateMonthlyTokenReport(year: Int, month: Int): ByteArrayResource {
        val yearMonth = YearMonth.of(year, month)
        val startDate = yearMonth.atDay(1)
        val endDate = yearMonth.atEndOfMonth()

        val consumptionRows = studentTokenHistoryRepository.findMonthlyTokenConsumption(startDate, endDate)
        val rawTokenNames = studentTokenHistoryRepository.findDistinctTokenNamesInRange(startDate, endDate)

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

        // Header row
        val headerRow = sheet.createRow(0)
        val headerCells = listOf("Register No", "Name") + columnHeaders + listOf("Total")
        headerCells.forEachIndexed { index, header ->
            val cell = headerRow.createCell(index)
            cell.setCellValue(header)
            cell.setCellStyle(headerStyle)
        }

        // Data rows
        var rowNum = 1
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

        autoSizeColumns(sheet, headerCells.size)

        val outputStream = ByteArrayOutputStream()
        workbook.use { it.write(outputStream) }
        return ByteArrayResource(outputStream.toByteArray())
    }

    /**
     * Generates a monthly food statistics report as an Excel (.xlsx) byte array.
     */
    fun generateMonthlyFoodReport(year: Int, month: Int): ByteArrayResource {
        val yearMonth = YearMonth.of(year, month)
        val startDate = yearMonth.atDay(1)
        val endDate = yearMonth.atEndOfMonth()

        val statsEntities = dailyMessStatsRepository.findByDateRange(startDate, endDate)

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
        val headers = listOf(
            "Date", "Bkf(M)", "Bkf(F)", "Bkf(Total)",
            "Ln(M)", "Ln(F)", "Ln(Total)",
            "Dnr(M)", "Dnr(F)", "Dnr(Total)",
            "Unverified"
        )
        val headerRow = sheet.createRow(0)
        headers.forEachIndexed { index, header ->
            val cell = headerRow.createCell(index)
            cell.setCellValue(header)
            cell.setCellStyle(headerStyle)
        }

        val totals = LongArray(headers.size - 1) // exclude Date column

        var rowNum = 1
        for (entity in statsEntities) {
            val row = sheet.createRow(rowNum)
            val s = entity.stats
            val m = s.male
            val f = s.female

            row.createCell(0).setCellValue(entity.date.toString())
            row.createCell(0).setCellStyle(dataStyle)

            val values = longArrayOf(
                m.breakfast.total.toLong(), f.breakfast.total.toLong(),
                (m.breakfast.total + f.breakfast.total).toLong(),
                m.lunch.total.toLong(), f.lunch.total.toLong(),
                (m.lunch.total + f.lunch.total).toLong(),
                m.dinner.total.toLong(), f.dinner.total.toLong(),
                (m.dinner.total + f.dinner.total).toLong(),
                s.unverified.toLong()
            )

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

        autoSizeColumns(sheet, headers.size)

        val outputStream = ByteArrayOutputStream()
        workbook.use { it.write(outputStream) }
        return ByteArrayResource(outputStream.toByteArray())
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

    private fun autoSizeColumns(sheet: Sheet, columnCount: Int) {
        for (i in 0 until columnCount) {
            sheet.autoSizeColumn(i)
        }
    }
}
