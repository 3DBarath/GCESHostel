package com.barath.gceshostelserver.service.billing

import org.apache.pdfbox.Loader
import org.apache.pdfbox.text.PDFTextStripper
import org.apache.poi.ss.usermodel.CellType
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

class MessBillReportRenderTest {

    private val month = YearMonth.of(2026, 10)
    private fun bd(v: String) = BigDecimal(v).setScale(2)

    private fun line(i: Int): LineView {
        val vacated = if (i == 5) LocalDate.of(2026, 10, 13) else null
        val mess = if (vacated != null) 10 else 28
        val eggs = i % 3
        val current = BigDecimal(mess * 60 + eggs * 7 + 90 + 312)
        val previous = if (i % 7 == 0) bd("2363") else bd("0")
        return LineView(
            studentId = "s$i", hostel = "POTHIGAI", serialNo = i,
            registerNo = if (i == 9) null else "8301261032${"%02d".format(i)}",
            name = when (i) {
                3 -> "A VERY LONG STUDENT NAME THAT DOES NOT FIT IN ONE LINE OF THE COLUMN"
                4 -> "SELVAN அ" // a Tamil letter the PDF font cannot draw
                else -> "STUDENT $i"
            },
            dept = "CSE", year = 1 + i % 4, roomNumber = if (i == 2) null else "40${i % 10}",
            monthDays = 31, admissionDays = 0, commonDays = 3, reductionDays = 31 - 3 - mess, messDays = mess,
            messAmount = bd((mess * 60).toString()),
            tokens = listOf(LineTokenView("Egg", eggs, bd((eggs * 7).toString())), LineTokenView("Chicken", 2, bd("90"))),
            salaryAmount = bd("312"), salaryApplies = true,
            currentAmount = current.setScale(2), previousDues = previous, totalAmount = current.setScale(2) + previous,
            joinedOn = null, vacatedOn = vacated, remarks = null, reductions = emptyList()
        )
    }

    private fun report(
        lines: List<LineView>, finalized: Boolean = true,
        tokenRates: List<Pair<String, String>> = listOf("Egg" to "7", "Chicken" to "45")
    ): BillReport {
        val rate = { v: String -> RateView(bd("1000"), 10, BigDecimal(v), BigDecimal(v), BigDecimal(v)) }
        val view = BillMonthView(
            year = 2026, month = 10, monthDays = 31, status = if (finalized) "FINALIZED" else "DRAFT", saved = true,
            revision = 1, version = 1,
            config = ConfigView(
                bd("1000"), bd("1000"), bd("1000"), bd("1000"), bd("1000"), bd("1000"), bd("1000"), bd("500"),
                bd("3120"), BigDecimal("60"), BigDecimal("312"),
                listOf(LocalDate.of(2026, 10, 2)),
                tokenRates.map { (n, r) -> TokenChargeView(n, bd("1000"), BigDecimal(r)) }
            ),
            totalExpense = bd("7000"), netExpense = bd("6500"),
            rates = mapOf("daily" to rate("60"), "salary" to rate("312")),
            tokens = tokenRates.map { (n, r) -> TokenView(n, 10, listOf("Monday dinner"), false, rate(r)) },
            issues = emptyList(), totals = emptyMap(), lines = lines, excluded = emptyList(),
            updatedBy = "OFF001", updatedAt = null, finalizedBy = "OFF001", finalizedAt = null
        )
        return BillReport(
            month, Hostel.POTHIGAI, finalized, 1, BigDecimal("60"), BigDecimal("312"),
            tokenRates.map { (n, r) -> ReportToken(n, BigDecimal(r)) }, lines, view
        )
    }

    @Test
    fun `the PDF repeats the header on every page, puts the title on page 1 only and numbers the pages`() {
        val lines = (1..80).map(::line)
        Loader.loadPDF(MessBillPdfRenderer.render(report(lines))).use { pdf ->
            assertTrue(pdf.numberOfPages >= 3, "80 rows need at least 3 pages, got ${pdf.numberOfPages}")
            val stripper = PDFTextStripper()
            val pages = (1..pdf.numberOfPages).map { p -> stripper.startPage = p; stripper.endPage = p; stripper.getText(pdf) }
            assertTrue(pages[0].contains("GOVERNMENT COLLEGE OF ENGINEERING SRIRANGAM"))
            assertTrue(pages[0].contains("POTHIGAI BOYS HOSTEL MESS BILL FOR THE MONTH OF OCTOBER 2026"))
            pages.drop(1).forEach { assertFalse(it.contains("GOVERNMENT COLLEGE"), "title repeated after page 1") }
            pages.forEachIndexed { i, text ->
                assertTrue(text.contains("NAME OF THE STUDENT"), "header missing on page ${i + 1}")
                assertTrue(text.contains("PAGE ${i + 1}"), "page number missing on page ${i + 1}")
            }
            val all = pages.joinToString("\n")
            (1..80).forEach { n -> assertTrue(Regex("(?m)^$n\\b").containsMatchIn(all), "row $n missing") }
            assertTrue(all.replace(Regex("\\s+"), " ").contains("STUDENT 5 Vacated on 13.10.2026"), "vacated note (wraps inside the name cell)")
            assertTrue(all.contains("SELVAN ?"), "characters the font cannot draw are replaced, not dropped silently")
            assertFalse(all.contains("DRAFT"))
        }
    }

    @Test
    fun `a draft PDF says so`() {
        Loader.loadPDF(MessBillPdfRenderer.render(report((1..3).map(::line), finalized = false))).use { pdf ->
            assertTrue(PDFTextStripper().getText(pdf).contains("DRAFT - NOT FINAL"))
        }
    }

    @Test
    fun `the workbook keeps identifiers as text and recalculates totals from formulas`() {
        val lines = (1..40).map(::line)
        XSSFWorkbook(ByteArrayInputStream(MessBillExcelRenderer.render(report(lines)))).use { wb ->
            val sheet = wb.getSheetAt(0)
            val headerRow = (0..sheet.lastRowNum).first { sheet.getRow(it)?.getCell(0)?.stringCellValue?.startsWith("S.") == true }
            val first = sheet.getRow(headerRow + 1)
            assertEquals(CellType.STRING, first.getCell(2).cellType)
            assertEquals("830126103201", first.getCell(2).stringCellValue)
            assertEquals("@", first.getCell(2).cellStyle.dataFormatString)
            assertEquals(CellType.FORMULA, first.getCell(17).cellType)
            assertEquals(CellType.FORMULA, first.getCell(19).cellType)
            val evaluator = wb.creationHelper.createFormulaEvaluator()
            val totalBefore = evaluator.evaluate(first.getCell(19)).numberValue
            assertEquals(lines[0].totalAmount.toDouble(), totalBefore, 0.001)
            // Previous dues edited in Excel: the row total and the grand total follow.
            val totalRow = sheet.getRow(headerRow + 1 + lines.size)
            val grandBefore = evaluator.evaluate(totalRow.getCell(19)).numberValue
            assertEquals(lines.sumOf { it.totalAmount }.toDouble(), grandBefore, 0.001)
            first.getCell(18).setCellValue(first.getCell(18).numericCellValue + 500)
            evaluator.clearAllCachedResultValues()
            assertEquals(totalBefore + 500, evaluator.evaluate(first.getCell(19)).numberValue, 0.001)
            assertEquals(grandBefore + 500, evaluator.evaluate(totalRow.getCell(19)).numberValue, 0.001)
            // A student without a register number gets an empty text cell, not 0.
            val ninth = sheet.getRow(headerRow + 9)
            assertTrue(ninth.getCell(2) == null || ninth.getCell(2).cellType == CellType.BLANK || ninth.getCell(2).stringCellValue.isEmpty())
        }
    }

    @Test
    fun `with Egg and Chicken the columns match the reference, and each further token type gets its own pair`() {
        val two = MessBillReportColumns.columns(report((1..3).map(::line)))
        assertEquals(20, two.size)
        assertEquals(560f, two.sumOf { it.pdfWidth.toDouble() }.toFloat(), 0.01f)
        assertEquals(
            listOf("Total No of Egg", "Total Egg Cost @Rs.7/-", "Total No of Chicken", "Total Chicken Cost @Rs.45/-"),
            two.subList(12, 16).map { it.label }
        )

        // A third type the mess head adds: its line values, PDF columns and Excel formulas follow.
        val added = "Mutton"
        val lines = (1..3).map { i ->
            line(i).let { l ->
                l.copy(
                    tokens = l.tokens + LineTokenView(added, 1, bd("100")),
                    currentAmount = l.currentAmount + bd("100"), totalAmount = l.totalAmount + bd("100")
                )
            }
        }
        val three = report(lines, tokenRates = listOf("Egg" to "7", "Chicken" to "45", added to "100"))
        val columns = MessBillReportColumns.columns(three)
        assertEquals(22, columns.size)
        assertTrue(columns.sumOf { it.pdfWidth.toDouble() } <= 560.01, "the table still fits an A4 page")
        assertEquals("Total $added Cost @Rs.100/-", columns[17].label)
        assertEquals("100", columns[17].display(lines[0]))
        Loader.loadPDF(MessBillPdfRenderer.render(three)).use { pdf ->
            // Vertical header text comes out of the PDF in fragments: compare without whitespace.
            val text = PDFTextStripper().getText(pdf).replace(Regex("\\s+"), "")
            assertTrue(text.contains("TotalNoof$added") && text.contains("Total${added}Cost@Rs.100/-"))
        }
        XSSFWorkbook(ByteArrayInputStream(MessBillExcelRenderer.render(three))).use { wb ->
            val sheet = wb.getSheetAt(0)
            val headerRow = (0..sheet.lastRowNum).first { sheet.getRow(it)?.getCell(0)?.stringCellValue?.startsWith("S.") == true }
            val header = sheet.getRow(headerRow)
            val current = (0 until header.lastCellNum).first { header.getCell(it).stringCellValue.startsWith("Mess Bill for") }
            val evaluator = wb.creationHelper.createFormulaEvaluator()
            lines.forEachIndexed { i, l ->
                assertEquals(l.currentAmount.toDouble(), evaluator.evaluate(sheet.getRow(headerRow + 1 + i).getCell(current)).numberValue, 0.001)
            }
            val rates = wb.getSheet("Rates")
            val rateNames = (0..rates.lastRowNum).mapNotNull { rates.getRow(it)?.getCell(0)?.takeIf { c -> c.cellType == CellType.STRING }?.stringCellValue }
            assertTrue(listOf("Egg", "Chicken", added).all { "$it dividing rate" in rateNames }, rateNames.toString())
        }
    }
}
