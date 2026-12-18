package com.barath.gceshostelserver.controller

import com.barath.common.exception.ValidationException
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
        @RequestParam month: Int,
        @RequestParam(defaultValue = "ALL") gender: String,
        @RequestParam(defaultValue = "0") studyYear: Int,
        @RequestParam(defaultValue = "") dept: String
    ): ResponseEntity<ByteArrayResource> {
        val normalized = normalizeGender(gender)
        val (y, d) = normalizeClass(studyYear, dept)
        val resource = reportService.generateMonthlyTokenReport(year, month, normalized, y, d)
        val filename = reportFilename("token-report", year, month, normalized, y, d)
        return ResponseEntity.ok()
            .header("Content-Disposition", "attachment; filename=\"$filename\"")
            .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
            .body(resource)
    }

    @GetMapping("/food/monthly")
    fun downloadFoodReport(
        @RequestParam year: Int,
        @RequestParam month: Int,
        @RequestParam(defaultValue = "ALL") gender: String,
        @RequestParam(defaultValue = "0") studyYear: Int,
        @RequestParam(defaultValue = "") dept: String
    ): ResponseEntity<ByteArrayResource> {
        val normalized = normalizeGender(gender)
        val (y, d) = normalizeClass(studyYear, dept)
        val resource = reportService.generateMonthlyFoodReport(year, month, normalized, y, d)
        val filename = reportFilename("food-report", year, month, normalized, y, d)
        return ResponseEntity.ok()
            .header("Content-Disposition", "attachment; filename=\"$filename\"")
            .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
            .body(resource)
    }

    private fun normalizeGender(gender: String): String {
        val value = gender.uppercase()
        if (value !in setOf("ALL", "MALE", "FEMALE")) {
            throw ValidationException("gender must be ALL, MALE or FEMALE")
        }
        return value
    }

    /** Student year 0 means every year; a department is letters, digits, spaces, "&" or "-" only. */
    private fun normalizeClass(studyYear: Int, dept: String): Pair<Int, String> {
        if (studyYear !in 0..6) throw ValidationException("studyYear must be 0 to 6")
        val d = dept.trim()
        if (d.length > 40 || !d.matches(Regex("[A-Za-z0-9 &.-]*"))) {
            throw ValidationException("dept is not a department name")
        }
        return studyYear to d
    }

    private fun reportFilename(base: String, year: Int, month: Int, gender: String, studyYear: Int = 0, dept: String = ""): String {
        val classPart = listOfNotNull(studyYear.takeIf { it > 0 }?.let { "-year$it" }, dept.takeIf { it.isNotEmpty() }?.let { "-" + it.lowercase().replace(Regex("[^a-z0-9]+"), "") })
            .joinToString("")
        val suffix = (if (gender == "ALL") "" else "-${gender.lowercase()}") + classPart
        return "$base-$year-${month.toString().padStart(2, '0')}$suffix.xlsx"
    }
}
