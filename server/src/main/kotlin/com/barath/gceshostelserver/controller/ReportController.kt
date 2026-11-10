package com.barath.gceshostelserver.controller

import com.barath.gceshostelserver.service.ReportService
import org.springframework.core.io.ByteArrayResource
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException

@RestController
@RequestMapping("/api/reports")
class ReportController(
    private val reportService: ReportService
) {

    @GetMapping("/tokens/monthly")
    fun downloadTokenReport(
        @RequestParam year: Int,
        @RequestParam month: Int,
        @RequestParam(defaultValue = "ALL") gender: String
    ): ResponseEntity<ByteArrayResource> {
        val normalized = normalizeGender(gender)
        val resource = reportService.generateMonthlyTokenReport(year, month, normalized)
        val filename = reportFilename("token-report", year, month, normalized)
        return ResponseEntity.ok()
            .header("Content-Disposition", "attachment; filename=\"$filename\"")
            .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
            .body(resource)
    }

    @GetMapping("/food/monthly")
    fun downloadFoodReport(
        @RequestParam year: Int,
        @RequestParam month: Int,
        @RequestParam(defaultValue = "ALL") gender: String
    ): ResponseEntity<ByteArrayResource> {
        val normalized = normalizeGender(gender)
        val resource = reportService.generateMonthlyFoodReport(year, month, normalized)
        val filename = reportFilename("food-report", year, month, normalized)
        return ResponseEntity.ok()
            .header("Content-Disposition", "attachment; filename=\"$filename\"")
            .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
            .body(resource)
    }

    private fun normalizeGender(gender: String): String {
        val value = gender.uppercase()
        if (value !in setOf("ALL", "MALE", "FEMALE")) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "gender must be ALL, MALE or FEMALE")
        }
        return value
    }

    private fun reportFilename(base: String, year: Int, month: Int, gender: String): String {
        val suffix = if (gender == "ALL") "" else "-${gender.lowercase()}"
        return "$base-$year-${month.toString().padStart(2, '0')}$suffix.xlsx"
    }
}
