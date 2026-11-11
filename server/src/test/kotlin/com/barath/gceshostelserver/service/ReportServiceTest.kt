package com.barath.gceshostelserver.service

import com.barath.gceshostelserver.data.entity.DailyMessStatsEntity
import com.barath.gceshostelserver.data.entity.json.DailyGenderStats
import com.barath.gceshostelserver.data.entity.json.DailyMessStatsJson
import com.barath.gceshostelserver.data.entity.json.MealStats
import com.barath.gceshostelserver.repository.DailyMessStatsRepository
import com.barath.gceshostelserver.repository.StudentTokenHistoryRepository
import org.apache.poi.ss.usermodel.HorizontalAlignment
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

    private fun foodStats(maleBreakfast: Int, femaleBreakfast: Int): DailyMessStatsEntity {
        val entity = DailyMessStatsEntity(LocalDate.of(2026, 2, 3))
        entity.stats = DailyMessStatsJson(
            male = DailyGenderStats(breakfast = MealStats(total = maleBreakfast)),
            female = DailyGenderStats(breakfast = MealStats(total = femaleBreakfast))
        )
        return entity
    }

    @Test
    @DisplayName("Token report shows the college letterhead and freezes the header row")
    fun tokenReportTitleAndHeader() {
        Mockito.`when`(tokenRepository.findMonthlyTokenConsumption(febStart, febEnd, ""))
            .thenReturn(listOf(arrayOf<Any>("123", "Alice", "Idli", 2L)))
        Mockito.`when`(tokenRepository.findDistinctTokenNamesInRange(febStart, febEnd, ""))
            .thenReturn(listOf("Idli"))

        XSSFWorkbook(service.generateMonthlyTokenReport(2026, 2, "ALL").inputStream).use { wb ->
            val sheet = wb.getSheet("Token Consumption")

            assertEquals("Government College of Engineering, Srirangam - Trichy", sheet.getRow(0).getCell(0).stringCellValue)
            assertEquals("Monthly Token Consumption Report", sheet.getRow(1).getCell(0).stringCellValue)
            assertEquals(
                "Hostel: Pothigai (Boys) and Kaveri (Girls)    Month: February 2026    Period: 01-02-2026 to 28-02-2026",
                sheet.getRow(2).getCell(0).stringCellValue
            )

            assertEquals("Register No", sheet.getRow(4).getCell(0).stringCellValue)
            assertEquals("Idli", sheet.getRow(4).getCell(2).stringCellValue)
            assertEquals("123", sheet.getRow(5).getCell(0).stringCellValue)
            assertEquals(2.0, sheet.getRow(5).getCell(3).numericCellValue)

            assertTrue(sheet.paneInformation.isFreezePane)
            assertEquals(5.toShort(), sheet.paneInformation.horizontalSplitPosition)
        }
    }

    @Test
    @DisplayName("Token report uses wide name columns and a centred title block")
    fun tokenReportColumnWidthsAndCentredTitle() {
        Mockito.`when`(tokenRepository.findMonthlyTokenConsumption(febStart, febEnd, ""))
            .thenReturn(listOf(arrayOf<Any>("830123103001", "Thangamari Subhidhsa R", "Chicken", 0L)))
        Mockito.`when`(tokenRepository.findDistinctTokenNamesInRange(febStart, febEnd, ""))
            .thenReturn(listOf("Chicken"))

        XSSFWorkbook(service.generateMonthlyTokenReport(2026, 2, "ALL").inputStream).use { wb ->
            val sheet = wb.getSheet("Token Consumption")

            assertEquals(18 * 256, sheet.getColumnWidth(0))
            assertEquals(30 * 256, sheet.getColumnWidth(1))
            assertEquals(12 * 256, sheet.getColumnWidth(2))
            assertEquals(12 * 256, sheet.getColumnWidth(3))

            for (rowIndex in 0..3) {
                val cell = sheet.getRow(rowIndex).getCell(0)
                assertEquals(HorizontalAlignment.CENTER, cell.cellStyle.alignment, "title row $rowIndex")
            }
        }
    }

    @Test
    @DisplayName("Token report filters students by gender")
    fun tokenReportGenderFilter() {
        Mockito.`when`(tokenRepository.findMonthlyTokenConsumption(febStart, febEnd, "MALE"))
            .thenReturn(listOf(arrayOf<Any>("123", "Alice", "Idli", 2L)))
        Mockito.`when`(tokenRepository.findDistinctTokenNamesInRange(febStart, febEnd, "MALE"))
            .thenReturn(listOf("Idli"))

        XSSFWorkbook(service.generateMonthlyTokenReport(2026, 2, "MALE").inputStream).use { wb ->
            val sheet = wb.getSheet("Token Consumption")

            assertEquals("Hostel: Pothigai (Boys)    Month: February 2026    Period: 01-02-2026 to 28-02-2026", sheet.getRow(2).getCell(0).stringCellValue)
            assertEquals("123", sheet.getRow(5).getCell(0).stringCellValue)
        }

        Mockito.verify(tokenRepository).findMonthlyTokenConsumption(febStart, febEnd, "MALE")
        Mockito.verify(tokenRepository).findDistinctTokenNamesInRange(febStart, febEnd, "MALE")
    }

    @Test
    @DisplayName("Food report shows the college letterhead, header row and total row")
    fun foodReportTitleAndTotals() {
        Mockito.`when`(statsRepository.findByDateRange(febStart, febEnd))
            .thenReturn(listOf(foodStats(maleBreakfast = 7, femaleBreakfast = 9)))

        XSSFWorkbook(service.generateMonthlyFoodReport(2026, 2, "ALL").inputStream).use { wb ->
            val sheet = wb.getSheet("Food Stats")

            assertEquals("Government College of Engineering, Srirangam - Trichy", sheet.getRow(0).getCell(0).stringCellValue)
            assertEquals("Monthly Food Statistics Report", sheet.getRow(1).getCell(0).stringCellValue)
            assertEquals("Date", sheet.getRow(4).getCell(0).stringCellValue)
            assertEquals("Bkf(M)", sheet.getRow(4).getCell(1).stringCellValue)
            assertEquals(7.0, sheet.getRow(5).getCell(1).numericCellValue)
            assertEquals(9.0, sheet.getRow(5).getCell(2).numericCellValue)
            assertEquals(16.0, sheet.getRow(5).getCell(3).numericCellValue)

            assertTrue(sheet.paneInformation.isFreezePane)
            assertEquals(5.toShort(), sheet.paneInformation.horizontalSplitPosition)
        }
    }

    @Test
    @DisplayName("Food report for one gender drops the other gender columns")
    fun foodReportSingleGender() {
        Mockito.`when`(statsRepository.findByDateRange(febStart, febEnd))
            .thenReturn(listOf(foodStats(maleBreakfast = 7, femaleBreakfast = 9)))

        XSSFWorkbook(service.generateMonthlyFoodReport(2026, 2, "MALE").inputStream).use { wb ->
            val sheet = wb.getSheet("Food Stats")

            assertEquals("Hostel: Pothigai (Boys)    Month: February 2026    Period: 01-02-2026 to 28-02-2026", sheet.getRow(2).getCell(0).stringCellValue)
            assertEquals("Date", sheet.getRow(4).getCell(0).stringCellValue)
            assertEquals("Bkf", sheet.getRow(4).getCell(1).stringCellValue)
            assertEquals("Unverified", sheet.getRow(4).getCell(4).stringCellValue)
            assertEquals(7.0, sheet.getRow(5).getCell(1).numericCellValue)
            assertEquals(7.0, sheet.getRow(6).getCell(1).numericCellValue)
        }
    }
}
