package com.barath.gceshostelserver.service

import com.barath.gceshostelserver.data.entity.DailyMessStatsEntity
import com.barath.gceshostelserver.data.entity.json.DailyGenderStats
import com.barath.gceshostelserver.data.entity.json.DailyMessStatsJson
import com.barath.gceshostelserver.data.entity.json.GroupMealStats
import com.barath.gceshostelserver.data.entity.json.MealStats
import com.barath.gceshostelserver.repository.DailyMessStatsRepository
import com.barath.gceshostelserver.repository.StudentTokenHistoryRepository
import org.apache.poi.ss.usermodel.CellType
import org.apache.poi.ss.usermodel.HorizontalAlignment
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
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

    private fun row(id: String, reg: String, name: String, year: Int, dept: String, gender: String, token: String, n: Long) =
        arrayOf<Any?>(id, reg, name, year, dept, gender, token, n)

    private fun foodStats(day: Int, maleBreakfast: Int, femaleBreakfast: Int, groups: List<GroupMealStats>? = null): DailyMessStatsEntity {
        val entity = DailyMessStatsEntity(LocalDate.of(2026, 2, day))
        entity.stats = DailyMessStatsJson(
            male = DailyGenderStats(breakfast = MealStats(total = maleBreakfast)),
            female = DailyGenderStats(breakfast = MealStats(total = femaleBreakfast)),
            unverified = 5,
            groups = groups
        )
        return entity
    }

    @Test
    @DisplayName("Token report: letterhead, class columns, one column per token type, Total row")
    fun tokenReportLayout() {
        Mockito.`when`(tokenRepository.findMonthlyTokenConsumptionDetailed(febStart, febEnd, "", 0, ""))
            .thenReturn(listOf(
                row("a", "123", "Alice", 2, "CSE", "FEMALE", "Egg", 2L),
                row("a", "123", "Alice", 2, "CSE", "FEMALE", "Chicken", 1L),
                row("b", "456", "Bala", 1, "ECE", "MALE", "Egg", 3L)
            ))

        XSSFWorkbook(service.generateMonthlyTokenReport(2026, 2, "ALL").inputStream).use { wb ->
            val sheet = wb.getSheet("Token Consumption")
            assertEquals("Government College of Engineering, Srirangam - Trichy", sheet.getRow(0).getCell(0).stringCellValue)
            assertEquals("Monthly Token Consumption Report", sheet.getRow(1).getCell(0).stringCellValue)
            assertEquals(
                "Hostel: Pothigai (Boys) and Kaveri (Girls)    Month: February 2026    Period: 01-02-2026 to 28-02-2026",
                sheet.getRow(2).getCell(0).stringCellValue
            )
            val header = sheet.getRow(4)
            assertEquals(listOf("S.No", "Register No", "Name", "Year", "Department", "Hostel", "Egg", "Chicken", "Total"),
                (0..8).map { header.getCell(it).stringCellValue })

            // First year first, then second year.
            val bala = sheet.getRow(5)
            assertEquals("456", bala.getCell(1).stringCellValue)
            assertEquals("Pothigai", bala.getCell(5).stringCellValue)
            assertEquals(3.0, bala.getCell(6).numericCellValue)
            assertEquals(0.0, bala.getCell(7).numericCellValue)
            val alice = sheet.getRow(6)
            assertEquals("Kaveri", alice.getCell(5).stringCellValue)
            assertEquals(3.0, alice.getCell(8).numericCellValue)

            val total = sheet.getRow(7)
            assertEquals("Total", total.getCell(0).stringCellValue)
            assertEquals(5.0, total.getCell(6).numericCellValue)
            assertEquals(1.0, total.getCell(7).numericCellValue)
            assertEquals(6.0, total.getCell(8).numericCellValue)

            assertTrue(sheet.paneInformation.isFreezePane)
            assertEquals(5.toShort(), sheet.paneInformation.horizontalSplitPosition)
            for (r in 0..3) assertEquals(HorizontalAlignment.CENTER, sheet.getRow(r).getCell(0).cellStyle.alignment)
            assertEquals(18 * 256, sheet.getColumnWidth(1))
            assertEquals(30 * 256, sheet.getColumnWidth(2))

            val summary = wb.getSheet("Summary by class")
            assertNotNull(summary)
            assertEquals("Year", summary.getRow(4).getCell(0).stringCellValue)
            assertEquals("1", summary.getRow(5).getCell(0).stringCellValue)
            assertEquals("ECE", summary.getRow(5).getCell(1).stringCellValue)
            assertEquals(6.0, summary.getRow(7).getCell(5).numericCellValue)
        }
    }

    @Test
    @DisplayName("Token report passes the hostel, year and department filters to the query")
    fun tokenReportFilters() {
        Mockito.`when`(tokenRepository.findMonthlyTokenConsumptionDetailed(febStart, febEnd, "MALE", 3, "ECE"))
            .thenReturn(listOf(row("b", "456", "Bala", 3, "ECE", "MALE", "Egg", 3L)))

        XSSFWorkbook(service.generateMonthlyTokenReport(2026, 2, "MALE", 3, " ECE ").inputStream).use { wb ->
            val sheet = wb.getSheet("Token Consumption")
            assertEquals("Hostel: Pothigai (Boys)    Month: February 2026    Period: 01-02-2026 to 28-02-2026", sheet.getRow(2).getCell(0).stringCellValue)
            assertTrue(sheet.getRow(3).getCell(0).stringCellValue.contains("Showing: Year 3, ECE"))
            assertEquals("456", sheet.getRow(5).getCell(1).stringCellValue)
        }
        Mockito.verify(tokenRepository).findMonthlyTokenConsumptionDetailed(febStart, febEnd, "MALE", 3, "ECE")
    }

    @Test
    @DisplayName("Food report: real dates, spelled-out meal columns, Boys + Girls = Total, Total row")
    fun foodReportBothHostels() {
        Mockito.`when`(statsRepository.findByDateRange(febStart, febEnd))
            .thenReturn(listOf(foodStats(3, maleBreakfast = 7, femaleBreakfast = 9)))

        XSSFWorkbook(service.generateMonthlyFoodReport(2026, 2, "ALL").inputStream).use { wb ->
            val sheet = wb.getSheet("Food Stats")
            assertEquals("Monthly Food Count Report", sheet.getRow(1).getCell(0).stringCellValue)
            val header = sheet.getRow(4)
            assertEquals("Date", header.getCell(0).stringCellValue)
            assertEquals("Day", header.getCell(1).stringCellValue)
            assertEquals("Breakfast - Boys", header.getCell(2).stringCellValue)
            assertEquals("Did not confirm", header.getCell(11).stringCellValue)

            val day = sheet.getRow(5)
            assertEquals(CellType.NUMERIC, day.getCell(0).cellType)
            assertEquals(LocalDate.of(2026, 2, 3), day.getCell(0).localDateTimeCellValue.toLocalDate())
            assertEquals("Tue", day.getCell(1).stringCellValue)
            assertEquals(7.0, day.getCell(2).numericCellValue)
            assertEquals(9.0, day.getCell(3).numericCellValue)
            assertEquals(16.0, day.getCell(4).numericCellValue)
            assertEquals(5.0, day.getCell(11).numericCellValue)
            assertEquals("Total", sheet.getRow(6).getCell(0).stringCellValue)
            assertEquals(16.0, sheet.getRow(6).getCell(4).numericCellValue)
        }
    }

    @Test
    @DisplayName("Food report for one hostel shows one column per meal; an old combined not-confirmed figure is not shown")
    fun foodReportSingleHostel() {
        Mockito.`when`(statsRepository.findByDateRange(febStart, febEnd))
            .thenReturn(listOf(foodStats(3, maleBreakfast = 7, femaleBreakfast = 9)))

        XSSFWorkbook(service.generateMonthlyFoodReport(2026, 2, "MALE").inputStream).use { wb ->
            val sheet = wb.getSheet("Food Stats")
            assertEquals("Hostel: Pothigai (Boys)    Month: February 2026    Period: 01-02-2026 to 28-02-2026", sheet.getRow(2).getCell(0).stringCellValue)
            assertEquals("Breakfast", sheet.getRow(4).getCell(2).stringCellValue)
            assertEquals("Did not confirm", sheet.getRow(4).getCell(5).stringCellValue)
            assertEquals(7.0, sheet.getRow(5).getCell(2).numericCellValue)
            assertEquals("-", sheet.getRow(5).getCell(5).stringCellValue)
            assertEquals(7.0, sheet.getRow(6).getCell(2).numericCellValue)
        }
    }

    @Test
    @DisplayName("Food report by year and department uses the per-class counts; older days say Not recorded")
    fun foodReportByClass() {
        val groups = listOf(
            GroupMealStats("MALE", 3, "ECE", breakfast = 4, lunch = 5, dinner = 6, unverified = 1),
            GroupMealStats("FEMALE", 3, "ECE", breakfast = 2, lunch = 2, dinner = 2, unverified = 0),
            GroupMealStats("MALE", 2, "ECE", breakfast = 9, lunch = 9, dinner = 9, unverified = 9)
        )
        Mockito.`when`(statsRepository.findByDateRange(febStart, febEnd))
            .thenReturn(listOf(foodStats(2, 50, 50), foodStats(3, 7, 9, groups)))

        XSSFWorkbook(service.generateMonthlyFoodReport(2026, 2, "ALL", 3, "ece").inputStream).use { wb ->
            val sheet = wb.getSheet("Food Stats")
            assertEquals("Not recorded", sheet.getRow(5).getCell(2).stringCellValue)
            val day = sheet.getRow(6)
            assertEquals(4.0, day.getCell(2).numericCellValue)  // breakfast boys
            assertEquals(2.0, day.getCell(3).numericCellValue)  // breakfast girls
            assertEquals(6.0, day.getCell(4).numericCellValue)  // breakfast total
            assertEquals(8.0, day.getCell(10).numericCellValue) // dinner total
            assertEquals(1.0, day.getCell(11).numericCellValue) // did not confirm
            val total = sheet.getRow(7)
            assertEquals(6.0, total.getCell(4).numericCellValue) // the old day is not totalled
            assertTrue(sheet.getRow(3).getCell(0).stringCellValue.contains("1 day(s) saved before year/department counts were kept"))
        }
    }
}
