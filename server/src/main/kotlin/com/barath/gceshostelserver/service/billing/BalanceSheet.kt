package com.barath.gceshostelserver.service.billing

import com.barath.common.exception.ValidationException
import org.apache.poi.ss.usermodel.Cell
import org.apache.poi.ss.usermodel.CellType
import org.apache.poi.ss.usermodel.DateUtil
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.security.MessageDigest

internal data class BalanceEntry(val id: String, val number: String?, val amount: BigDecimal)
internal data class BalanceImport(val entries: List<BalanceEntry>, val summary: BalanceUploadSummary)

internal object BalanceSheet {
    private val headings = listOf("Register Number", "Balance Amount")
    private val numberPattern = Regex("[0-9]+")
    private val amountPattern = Regex("[0-9]+(\\.[0-9]{1,2})?")

    fun template(entries: List<BalanceEntry>): ByteArray {
        roster(entries)
        return XSSFWorkbook().use { book ->
            val sheet = book.createSheet("Previous dues")
            sheet.createFreezePane(0, 1)
            val header = sheet.createRow(0)
            val bold = book.createCellStyle().apply { setFont(book.createFont().apply { this.bold = true }) }
            headings.forEachIndexed { i, title ->
                sheet.setColumnWidth(i, 26 * 256)
                header.createCell(i).apply { setCellValue(title); cellStyle = bold }
            }
            val text = book.createCellStyle().apply { dataFormat = book.createDataFormat().getFormat("@") }
            val money = book.createCellStyle().apply { dataFormat = book.createDataFormat().getFormat("0.00") }
            entries.forEachIndexed { index, entry ->
                val row = sheet.createRow(index + 1)
                row.createCell(0).apply { cellStyle = text; setCellValue(entry.number!!) }
                row.createCell(1).cellStyle = money
            }
            ByteArrayOutputStream().also { book.write(it) }.toByteArray()
        }
    }

    private fun roster(entries: List<BalanceEntry>): Map<String, BalanceEntry> {
        if (entries.isEmpty()) throw ValidationException("There are no students to bill.")
        val byNumber = mutableMapOf<String, BalanceEntry>()
        for (entry in entries) {
            val n = entry.number
            if (n == null || !numberPattern.matches(n)) throw ValidationException("Add a register or application number for student ${entry.id} first.")
            if (byNumber.put(n, entry) != null) throw ValidationException("Multiple students have number $n. Correct the student records first.")
        }
        return byNumber
    }

    private fun value(cell: Cell?, row: Int): String = when (cell?.cellType) {
        null, CellType.BLANK -> ""
        CellType.STRING -> cell.stringCellValue.trim()
        CellType.NUMERIC -> {
            if (DateUtil.isCellDateFormatted(cell)) throw ValidationException("Row $row contains a date. Enter a number.")
            BigDecimal.valueOf(cell.numericCellValue).stripTrailingZeros().toPlainString()
        }
        else -> throw ValidationException("Row $row must contain plain values. Remove formulas or errors.")
    }

    fun read(bytes: ByteArray, entries: List<BalanceEntry>): BalanceImport {
        val students = roster(entries)
        val firstRow = mutableMapOf<String, Int>()
        val imported = linkedMapOf<String, BalanceEntry>()
        val skipped = mutableMapOf<Int, SkippedBalance>()
        try {
            XSSFWorkbook(bytes.inputStream()).use { book ->
                if (book.numberOfSheets != 1) throw ValidationException("Upload a single worksheet with both hostels.")
                val sheet = book.getSheetAt(0)
                if (headings.indices.any { !value(sheet.getRow(0)?.getCell(it), 1).equals(headings[it], true) })
                    throw ValidationException("Use Register Number and Balance Amount as the two headings.")
                for (row in sheet) {
                    val i = row.rowNum + 1
                    if (i == 1) {
                        if (row.any { it.columnIndex > 1 && value(it, i).isNotEmpty() })
                            throw ValidationException("Use only the two template columns.")
                        continue
                    }
                    var n = ""
                    try {
                        n = value(row.getCell(0), i)
                        if (n.isEmpty() && row.all { value(it, i).isEmpty() }) continue
                        if (!numberPattern.matches(n)) throw ValidationException("Enter a numeric register or application number.")
                        val first = firstRow.putIfAbsent(n, i)
                        if (first != null) {
                            imported.remove(n)
                            skipped[first] = SkippedBalance(first, n.take(40), "Duplicate of row $i. Keep only one entry.")
                            throw ValidationException("Duplicate of row $first. Keep only one entry.")
                        }
                        if (n.length > 15 && row.getCell(0).cellType == CellType.NUMERIC)
                            throw ValidationException("Store long register numbers as text to avoid rounding.")
                        val student = students[n] ?: throw ValidationException("Not found in this month's student list.")
                        if (row.any { it.columnIndex > 1 && value(it, i).isNotEmpty() })
                            throw ValidationException("Remove extra columns.")
                        val raw = value(row.getCell(1), i)
                        if (raw.length > 16 || !amountPattern.matches(raw) || raw.toBigDecimal() > BigDecimal("9999999999"))
                            throw ValidationException("Enter a balance from 0 to 9999999999 with up to two decimals. Use 0 if paid.")
                        imported[n] = student.copy(amount = raw.toBigDecimal().setScale(2))
                    } catch (e: ValidationException) {
                        skipped[i] = SkippedBalance(i, n.take(40), e.message ?: "Invalid entry.")
                    }
                }
            }
        } catch (e: ValidationException) {
            throw e
        } catch (e: Exception) {
            throw ValidationException("Cannot read this file. Save the completed template as an unprotected .xlsx file.")
        }
        val missing = students.keys.filterNot { it in firstRow }
        return BalanceImport(imported.values.toList(),
            BalanceUploadSummary(imported.size, skipped.toSortedMap().values.toList(), missing))
    }

    // A saved upload is current only while the same students, numbers and amounts remain.
    fun fingerprint(entries: List<BalanceEntry>): String {
        val text = entries.sortedBy { it.id }.joinToString("\n") {
            "${it.id.length}:${it.id}:${it.number}:${it.amount.setScale(2).toPlainString()}"
        }
        return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.toByteArray()))
    }
}
