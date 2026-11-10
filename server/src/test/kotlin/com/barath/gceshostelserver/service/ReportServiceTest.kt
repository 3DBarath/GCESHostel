package com.barath.gceshostelserver.service

import com.barath.gceshostelserver.repository.DailyMessStatsRepository
import com.barath.gceshostelserver.repository.StudentTokenHistoryRepository
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import java.time.LocalDate

class ReportServiceTest {

    private val tokenRepository = Mockito.mock(StudentTokenHistoryRepository::class.java)
    private val statsRepository = Mockito.mock(DailyMessStatsRepository::class.java)
    private val service = ReportService(tokenRepository, statsRepository)

    private val febStart = LocalDate.of(2026, 2, 1)
    private val febEnd = LocalDate.of(2026, 2, 28)

    @Test
    @DisplayName("Token report shows title block and freezes the header row")
    fun tokenReportTitleAndHeader() {
        Mockito.`when`(tokenRepository.findMonthlyTokenConsumption(febStart, febEnd))
            .thenReturn(listOf(arrayOf<Any>("123", "Alice", "Idli", 2L)))
        Mockito.`when`(tokenRepository.findDistinctTokenNamesInRange(febStart, febEnd))
            .thenReturn(listOf("Idli"))

        XSSFWorkbook(service.generateMonthlyTokenReport(2026, 2).inputStream).use { wb ->
            val sheet = wb.getSheet("Token Consumption")

            assertEquals("GCES Hostel - Monthly Token Consumption Report", sheet.getRow(0).getCell(0).stringCellValue)
            assertEquals(
                "Month: February 2026    Period: 01-02-2026 to 28-02-2026",
                sheet.getRow(1).getCell(0).stringCellValue
            )

            assertEquals("Register No", sheet.getRow(3).getCell(0).stringCellValue)
            assertEquals("Idli", sheet.getRow(3).getCell(2).stringCellValue)
            assertEquals("123", sheet.getRow(4).getCell(0).stringCellValue)
            assertEquals(2.0, sheet.getRow(4).getCell(3).numericCellValue)

            assertTrue(sheet.paneInformation.isFreezePane)
            assertEquals(4.toShort(), sheet.paneInformation.horizontalSplitPosition)
        }
    }

    @Test
    @DisplayName("Food report shows title block, header row and total row")
    fun foodReportTitleAndTotals() {
        Mockito.`when`(statsRepository.findByDateRange(febStart, febEnd)).thenReturn(emptyList())

        XSSFWorkbook(service.generateMonthlyFoodReport(2026, 2).inputStream).use { wb ->
            val sheet = wb.getSheet("Food Stats")

            assertEquals("GCES Hostel - Monthly Food Statistics Report", sheet.getRow(0).getCell(0).stringCellValue)
            assertEquals(
                "Month: February 2026    Period: 01-02-2026 to 28-02-2026",
                sheet.getRow(1).getCell(0).stringCellValue
            )
            assertEquals("Date", sheet.getRow(3).getCell(0).stringCellValue)
            assertEquals("Bkf(M)", sheet.getRow(3).getCell(1).stringCellValue)

            assertTrue(sheet.paneInformation.isFreezePane)
            assertEquals(4.toShort(), sheet.paneInformation.horizontalSplitPosition)
        }
    }
}
