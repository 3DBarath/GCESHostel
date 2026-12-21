package com.barath.gceshostelserver.service.billing

import com.barath.common.exception.ValidationException
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream
import java.math.BigDecimal

class BalanceSheetTest {
    private val students = listOf(
        BalanceEntry("a", "123456", BigDecimal("500.00")),
        BalanceEntry("b", "912345678901", BigDecimal("2000"))
    )

    private fun sheet(edit: (org.apache.poi.ss.usermodel.Sheet) -> Unit): ByteArray {
        return XSSFWorkbook(BalanceSheet.template(students).inputStream()).use { book ->
            val s = book.getSheetAt(0)
            s.getRow(1).getCell(1).setCellValue(2000.0)
            s.getRow(2).getCell(1).setCellValue(0.0)
            edit(s)
            ByteArrayOutputStream().also { book.write(it) }.toByteArray()
        }
    }

    @Test fun replacesBalancesByNumberAndClearsPaidStudents() {
        val file = sheet { it.getRow(1).getCell(0).setCellValue(123456.0) }
        val rows = BalanceSheet.read(file, students.reversed()).entries
        assertEquals(listOf("a", "b"), rows.map { it.id })
        assertEquals(listOf("2000.00","0.00"), rows.map { it.amount.toPlainString() })
        assertEquals(rows, BalanceSheet.read(file, rows).entries)
        assertEquals(BalanceSheet.fingerprint(rows), BalanceSheet.fingerprint(rows.reversed()))
        assertNotEquals(BalanceSheet.fingerprint(rows), BalanceSheet.fingerprint(students))
        assertNotEquals(BalanceSheet.fingerprint(rows), BalanceSheet.fingerprint(rows.drop(1)))
    }

    @Test fun reportsUnknownAndMissingNumbersAndAppliesTheOtherRows() {
        val result = BalanceSheet.read(sheet { it.getRow(2).getCell(0).setCellValue("0000") }, students)
        assertEquals("a", result.entries.single().id)
        assertEquals(1, result.summary.updated)
        assertEquals("0000", result.summary.skipped.single().number)
        assertEquals(3, result.summary.skipped.single().row)
        assertEquals(listOf("912345678901"), result.summary.missing)
        assertNotEquals(BalanceSheet.fingerprint(students), BalanceSheet.fingerprint(result.entries))
    }

    @Test fun duplicateRowsAreBothSkippedEvenWhenOneBalanceIsInvalid() {
        val result = BalanceSheet.read(sheet {
            it.getRow(2).getCell(0).setCellValue("123456")
            it.getRow(2).getCell(1).setCellValue(-1.0)
        }, students)
        assertTrue(result.entries.isEmpty())
        assertEquals(listOf(2, 3), result.summary.skipped.map { it.row })
    }

    @Test fun skipsInvalidAmountsWithoutDiscardingOtherBalances() {
        val invalid = listOf(
            sheet { it.getRow(1).getCell(1).setCellValue(-1.0) },
            sheet { it.getRow(1).getCell(1).setCellValue(5.001) },
            sheet { it.getRow(1).getCell(1).cellFormula = "1+2" },
            sheet { it.getRow(1).getCell(1).setBlank() }
        )
        invalid.forEach {
            val result = BalanceSheet.read(it, students)
            assertEquals("b", result.entries.single().id)
            assertEquals(2, result.summary.skipped.single().row)
            assertTrue(result.summary.missing.isEmpty())
        }
    }

    @Test fun rejectsInvalidSheets() {
        val invalid = listOf(
            byteArrayOf(1, 2),
            sheet { it.getRow(0).getCell(1).setCellValue("Paid Amount") }
        )
        invalid.forEach { file ->
            assertThrows(ValidationException::class.java) { BalanceSheet.read(file, students) }
        }
    }

    @Test fun roundTripsThousandStudentsWithLongNumbersAndPaise() {
        val entries = (1..1000).map { BalanceEntry("s$it", (123456789012345000L + it).toString(), BigDecimal("12.50")) }
        val file = XSSFWorkbook(BalanceSheet.template(entries).inputStream()).use { book ->
            val s = book.getSheetAt(0)
            assertEquals(2, s.getRow(0).physicalNumberOfCells)
            for (i in 1..1000) s.getRow(i).getCell(1).setCellValue(12.50)
            ByteArrayOutputStream().also { book.write(it) }.toByteArray()
        }
        assertEquals(entries, BalanceSheet.read(file, entries).entries)
    }
}
