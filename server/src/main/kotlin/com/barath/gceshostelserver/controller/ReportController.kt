package com.barath.gceshostelserver.controller

import com.barath.gceshostelserver.service.ReportService
import org.springframework.core.io.ByteArrayResource
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/reports")
class ReportController(
    private val reportService: ReportService
) {

    @GetMapping("/tokens/monthly")
    fun downloadTokenReport(
        @RequestParam year: Int,
        @RequestParam month: Int
    ): ResponseEntity<ByteArrayResource> {
        val resource = reportService.generateMonthlyTokenReport(year, month)
        val filename = "token-report-$year-${month.toString().padStart(2, '0')}.xlsx"
        return ResponseEntity.ok()
            .header("Content-Disposition", "attachment; filename=\"$filename\"")
            .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
            .body(resource)
    }

    @GetMapping("/food/monthly")
    fun downloadFoodReport(
        @RequestParam year: Int,
        @RequestParam month: Int
    ): ResponseEntity<ByteArrayResource> {
        val resource = reportService.generateMonthlyFoodReport(year, month)
        val filename = "food-report-$year-${month.toString().padStart(2, '0')}.xlsx"
        return ResponseEntity.ok()
            .header("Content-Disposition", "attachment; filename=\"$filename\"")
            .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
            .body(resource)
    }
}
