package com.barath.gceshostelserver.service.billing

import org.apache.poi.ss.usermodel.BorderStyle
import org.apache.poi.ss.usermodel.FillPatternType
import org.apache.poi.ss.usermodel.HorizontalAlignment
import org.apache.poi.ss.usermodel.IndexedColors
import org.apache.poi.ss.usermodel.PrintSetup
import org.apache.poi.ss.usermodel.Sheet
import org.apache.poi.ss.usermodel.VerticalAlignment
import org.apache.poi.ss.util.CellRangeAddress
import org.apache.poi.ss.util.CellReference
import org.apache.poi.xssf.usermodel.XSSFCellStyle
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.io.ByteArrayOutputStream
import java.math.BigDecimal

/**
 * The same student-wise bill as the PDF, as an editable workbook. Register and
 * room numbers are text. "Mess Bill for <month>" and "Total Amt." are formulas,
 * so a changed previous due (or any amount) updates the total. A second sheet
 * shows how each rate was calculated, with one row per token type of the month.
 */
object MessBillExcelRenderer {

    private const val HEADER_ROW = 4

    fun render(report: BillReport): ByteArray {
        XSSFWorkbook().use { wb ->
            val styles = Styles(wb)
            val columns = MessBillReportColumns.columns(report)
            val sheet = wb.createSheet("${report.hostel.name.lowercase().replaceFirstChar { it.uppercase() }} mess bill")
            writeTitle(sheet, styles, report, columns.size)
            writeHeader(sheet, styles, columns)
            val col = columns.withIndex().associate { (i, c) -> c.key to i }
            val firstData = HEADER_ROW + 1
            report.lines.forEachIndexed { i, line ->
                val row = sheet.createRow(firstData + i)
                val shaded = MessBillReportColumns.shaded(report, line)
                columns.forEachIndexed { ci, c ->
                    val cell = row.createCell(ci)
                    when (c.key) {
                        "current" -> cell.cellFormula = columns.withIndex().filter { it.value.partOfCurrent }
                            .joinToString("+") { ref(it.index, firstData + i) }
                        "total" -> cell.cellFormula = "${ref(col.getValue("current"), firstData + i)}+${ref(col.getValue("previous"), firstData + i)}"
                        else -> when (val v = c.value(line)) {
                            null -> {}
                            is Number -> cell.setCellValue(v.toDouble())
                            else -> cell.setCellValue(v.toString())
                        }
                    }
                    cell.cellStyle = when {
                        c.kind == ColumnKind.TEXT && c.key == "name" -> if (shaded) styles.nameShaded else styles.name
                        c.kind == ColumnKind.TEXT -> if (shaded) styles.textShaded else styles.text
                        else -> if (shaded) styles.numberShaded else styles.number
                    }
                }
            }
            val last = firstData + report.lines.size - 1
            if (report.lines.isNotEmpty()) {
                val totalRow = sheet.createRow(last + 1)
                columns.forEachIndexed { ci, c ->
                    val cell = totalRow.createCell(ci)
                    cell.cellStyle = styles.totalNumber
                    if (c.key == "name") {
                        cell.setCellValue("TOTAL (${report.lines.size} students)")
                        cell.cellStyle = styles.totalText
                    } else if (c.summed) {
                        cell.cellFormula = "SUM(${ref(ci, firstData)}:${ref(ci, last)})"
                    }
                }
            }
            columns.forEachIndexed { i, c -> sheet.setColumnWidth(i, ((c.pdfWidth / 5.2f) * 256).toInt().coerceAtLeast(4 * 256)) }
            sheet.setColumnWidth(col.getValue("name"), 30 * 256)
            sheet.setColumnWidth(col.getValue("reg"), 15 * 256)
            sheet.createFreezePane(0, HEADER_ROW + 1)
            sheet.repeatingRows = CellRangeAddress(HEADER_ROW, HEADER_ROW, -1, -1)
            sheet.printSetup.paperSize = PrintSetup.A4_PAPERSIZE
            sheet.printSetup.landscape = false
            sheet.printSetup.fitWidth = 1
            sheet.printSetup.fitHeight = 0
            sheet.fitToPage = true
            sheet.footer.center = "PAGE &P"

            writeRates(wb, styles, report)
            wb.creationHelper.createFormulaEvaluator().evaluateAll()
            wb.forceFormulaRecalculation = true
            return ByteArrayOutputStream().also { wb.write(it) }.toByteArray()
        }
    }

    private fun writeTitle(sheet: Sheet, styles: Styles, report: BillReport, width: Int) {
        val lines = MessBillReportColumns.title(report) + listOfNotNull(MessBillReportColumns.draftNote(report))
        lines.forEachIndexed { i, text ->
            val row = sheet.createRow(i)
            row.createCell(0).apply {
                setCellValue(text)
                cellStyle = if (i < 2) styles.title else if (i == 2) styles.subtitle else styles.draft
            }
            sheet.addMergedRegion(CellRangeAddress(i, i, 0, width - 1))
        }
    }

    private fun writeHeader(sheet: Sheet, styles: Styles, columns: List<BillColumn>) {
        val row = sheet.createRow(HEADER_ROW)
        row.heightInPoints = 118f
        columns.forEachIndexed { i, c ->
            row.createCell(i).apply {
                setCellValue(c.label)
                cellStyle = if (c.vertical) styles.headerVertical else styles.header
            }
        }
    }

    private fun writeRates(wb: XSSFWorkbook, styles: Styles, report: BillReport) {
        val v = report.view
        val sheet = wb.createSheet("Rates")
        var r = 0
        fun row() = sheet.createRow(r++)
        fun label(text: String, style: XSSFCellStyle = styles.text) = row().also { it.createCell(0).apply { setCellValue(text); cellStyle = style } }

        label("GOVERNMENT COLLEGE OF ENGINEERING SRIRANGAM, TRICHY-12.", styles.titleLeft)
        label("BOTH HOSTEL MESS EXPENSES AND RATES FOR ${report.month.month.name} ${report.month.year}", styles.titleLeft)
        MessBillReportColumns.draftNote(report)?.let { label(it, styles.draftLeft) }
        r++
        row().apply {
            listOf("S.No", "Description", "Total Amount").forEachIndexed { i, h -> createCell(i).apply { setCellValue(h); cellStyle = styles.header } }
        }
        val c = v.config
        val items = listOf(
            "GROCERY" to c.grocery, "RICE" to c.rice, "VEGETABLES" to c.vegetables, "MILK" to c.milk,
            "GAS" to c.gas, "MISCELLANEOUS" to (c.miscellaneous ?: BigDecimal.ZERO), "BREAD & JAM" to (c.breadJam ?: BigDecimal.ZERO)
        ) + c.extraExpenses.map { it.label.uppercase() to it.amount }
        val firstItem = r
        items.forEachIndexed { i, (name, amount) ->
            row().apply {
                createCell(0).apply { setCellValue((i + 1).toDouble()); cellStyle = styles.number }
                createCell(1).apply { setCellValue(name); cellStyle = styles.name }
                createCell(2).apply { amount?.let { setCellValue(it.toDouble()) }; cellStyle = styles.money }
            }
        }
        val totalRow = r
        row().apply {
            createCell(1).apply { setCellValue("TOTAL"); cellStyle = styles.totalText }
            createCell(2).apply { cellFormula = "SUM(C${firstItem + 1}:C${totalRow})"; cellStyle = styles.totalMoney }
        }
        val incomeRow = r
        row().apply {
            createCell(1).apply { setCellValue("LESS INCOME - GUEST MESS BILL"); cellStyle = styles.name }
            createCell(2).apply { c.guestIncome?.let { setCellValue(it.toDouble()) }; cellStyle = styles.money }
        }
        val netRow = r
        row().apply {
            createCell(1).apply { setCellValue("TOTAL"); cellStyle = styles.totalText }
            createCell(2).apply { cellFormula = "C${totalRow + 1}-C${incomeRow + 1}"; cellStyle = styles.totalMoney }
        }
        r++
        row().apply {
            listOf("Rate", "Amount (Rs.)", "Divided by", "Divisor", "Calculated rate", "Approved rate").forEachIndexed { i, h ->
                createCell(i).apply { setCellValue(h); cellStyle = styles.header }
            }
        }
        fun rateRow(name: String, amountFormula: String?, amount: BigDecimal?, divisorName: String, rate: RateView) {
            val at = r
            row().apply {
                createCell(0).apply { setCellValue(name); cellStyle = styles.name }
                createCell(1).apply {
                    if (amountFormula != null) cellFormula = amountFormula else amount?.let { setCellValue(it.toDouble()) }
                    cellStyle = styles.money
                }
                createCell(2).apply { setCellValue(divisorName); cellStyle = styles.name }
                createCell(3).apply { setCellValue(rate.divisor.toDouble()); cellStyle = styles.number }
                createCell(4).apply { cellFormula = "IF(D${at + 1}=0,\"\",ROUND(B${at + 1}/D${at + 1},4))"; cellStyle = styles.rate }
                createCell(5).apply { rate.approved?.let { setCellValue(it.toDouble()) }; cellStyle = styles.totalMoney }
            }
        }
        rateRow("Per day mess bill rate (Boys and Girls)", "C${netRow + 1}", null, "Total mess days", v.rates.getValue("daily"))
        v.tokens.forEach { t -> rateRow("${t.name} dividing rate", null, t.rate.amount, "${t.name} tokens consumed", t.rate) }
        rateRow("Mess workers salary dividing rate", null, c.workersSalary, "Students with mess days", v.rates.getValue("salary"))
        r++
        label("Divisors count both hostels. Approved rates are the rates the office approved for billing.", styles.note)
        if (c.commonReductionDates.isNotEmpty()) {
            label("Common reduction dates: " + c.commonReductionDates.joinToString(", ") { "%02d.%02d.%d".format(it.dayOfMonth, it.monthValue, it.year) }, styles.note)
        }
        MessBillReportColumns.haltNote(report)?.let { label(it, styles.note) }
        sheet.setColumnWidth(0, 40 * 256)
        sheet.setColumnWidth(1, 34 * 256)
        sheet.setColumnWidth(2, 24 * 256)
        sheet.setColumnWidth(3, 12 * 256)
        sheet.setColumnWidth(4, 16 * 256)
        sheet.setColumnWidth(5, 14 * 256)
    }

    private fun ref(col: Int, row: Int) = CellReference(row, col, false, false).formatAsString()

    private class Styles(private val wb: XSSFWorkbook) {
        private val boldFont = wb.createFont().apply { bold = true; fontHeightInPoints = 9 }
        private val font = wb.createFont().apply { fontHeightInPoints = 9 }
        private val textFormat = wb.createDataFormat().getFormat("@")

        private fun base(shade: Boolean = false, f: org.apache.poi.ss.usermodel.Font = font) = wb.createCellStyle().apply {
            setFont(f)
            borderTop = BorderStyle.THIN; borderBottom = BorderStyle.THIN; borderLeft = BorderStyle.THIN; borderRight = BorderStyle.THIN
            verticalAlignment = VerticalAlignment.CENTER
            if (shade) {
                fillForegroundColor = IndexedColors.GREY_25_PERCENT.index
                fillPattern = FillPatternType.SOLID_FOREGROUND
            }
        }

        val title: XSSFCellStyle = wb.createCellStyle().apply {
            setFont(wb.createFont().apply { bold = true; fontHeightInPoints = 13 }); alignment = HorizontalAlignment.CENTER
        }
        val titleLeft: XSSFCellStyle = wb.createCellStyle().apply { setFont(wb.createFont().apply { bold = true; fontHeightInPoints = 12 }) }
        val subtitle: XSSFCellStyle = wb.createCellStyle().apply {
            setFont(wb.createFont().apply { fontHeightInPoints = 11 }); alignment = HorizontalAlignment.CENTER
        }
        val draft: XSSFCellStyle = wb.createCellStyle().apply {
            setFont(wb.createFont().apply { bold = true; fontHeightInPoints = 9 }); alignment = HorizontalAlignment.CENTER
        }
        val draftLeft: XSSFCellStyle = wb.createCellStyle().apply { setFont(wb.createFont().apply { bold = true; fontHeightInPoints = 9 }) }
        val note: XSSFCellStyle = wb.createCellStyle().apply { setFont(font) }
        val header: XSSFCellStyle = base(f = boldFont).apply { alignment = HorizontalAlignment.CENTER; wrapText = true }
        val headerVertical: XSSFCellStyle = base(f = boldFont).apply {
            alignment = HorizontalAlignment.CENTER; wrapText = true; rotation = 90
        }
        val text: XSSFCellStyle = base().apply { alignment = HorizontalAlignment.CENTER; dataFormat = textFormat }
        val textShaded: XSSFCellStyle = base(true).apply { alignment = HorizontalAlignment.CENTER; dataFormat = textFormat }
        val name: XSSFCellStyle = base().apply { alignment = HorizontalAlignment.LEFT; dataFormat = textFormat; wrapText = true }
        val nameShaded: XSSFCellStyle = base(true, boldFont).apply { alignment = HorizontalAlignment.LEFT; dataFormat = textFormat; wrapText = true }
        val number: XSSFCellStyle = base().apply { alignment = HorizontalAlignment.RIGHT }
        val numberShaded: XSSFCellStyle = base(true).apply { alignment = HorizontalAlignment.RIGHT }
        val money: XSSFCellStyle = base().apply { alignment = HorizontalAlignment.RIGHT; dataFormat = wb.createDataFormat().getFormat("#,##0.00") }
        val rate: XSSFCellStyle = base().apply { alignment = HorizontalAlignment.RIGHT; dataFormat = wb.createDataFormat().getFormat("0.0000") }
        val totalText: XSSFCellStyle = base(f = boldFont).apply { alignment = HorizontalAlignment.LEFT }
        val totalNumber: XSSFCellStyle = base(f = boldFont).apply { alignment = HorizontalAlignment.RIGHT }
        val totalMoney: XSSFCellStyle = base(f = boldFont).apply { alignment = HorizontalAlignment.RIGHT; dataFormat = wb.createDataFormat().getFormat("#,##0.00") }
    }
}
