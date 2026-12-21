package com.barath.gceshostelserver.controller

import com.barath.common.dto.ApiResponse
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.security.CurrentUserId
import com.barath.gceshostelserver.service.billing.AuditEntry
import com.barath.gceshostelserver.service.billing.BillAdjustmentRequest
import com.barath.gceshostelserver.service.billing.BillConfigRequest
import com.barath.gceshostelserver.service.billing.BillMonthView
import com.barath.gceshostelserver.service.billing.FinalizeRequest
import com.barath.gceshostelserver.service.billing.Hostel
import com.barath.gceshostelserver.service.billing.MessBillExcelRenderer
import com.barath.gceshostelserver.service.billing.MessBillPdfRenderer
import com.barath.gceshostelserver.service.billing.MessBillingService
import com.barath.gceshostelserver.service.billing.PeriodSummary
import com.barath.gceshostelserver.service.billing.ReopenRequest
import org.springframework.http.CacheControl
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

/** Monthly mess billing for the hostel office (GCESOffice "Mess billing"). */
@RestController
@RequestMapping("/api/office/mess-billing")
class MessBillingController(private val service: MessBillingService) {

    @GetMapping("/periods")
    fun periods(@CurrentUserId actor: String): ResponseEntity<ApiResponse<List<PeriodSummary>>> =
        ok(service.listPeriods(actor))

    @GetMapping("/{year}/{month}")
    fun month(@CurrentUserId actor: String, @PathVariable year: Int, @PathVariable month: Int): ResponseEntity<ApiResponse<BillMonthView>> =
        ok(service.getMonth(actor, year, month))

    @PutMapping("/{year}/{month}/config")
    fun saveConfig(
        @CurrentUserId actor: String, @PathVariable year: Int, @PathVariable month: Int,
        @RequestBody request: BillConfigRequest
    ): ResponseEntity<ApiResponse<BillMonthView>> = ok(service.saveConfig(actor, year, month, request), "Saved")

    @PutMapping("/{year}/{month}/students/{studentId}")
    fun saveAdjustment(
        @CurrentUserId actor: String, @PathVariable year: Int, @PathVariable month: Int,
        @PathVariable studentId: String, @RequestBody request: BillAdjustmentRequest
    ): ResponseEntity<ApiResponse<BillMonthView>> = ok(service.saveAdjustment(actor, year, month, studentId, request), "Saved")

    @GetMapping("/{year}/{month}/balances.xlsx")
    fun balanceTemplate(@CurrentUserId actor: String, @PathVariable year: Int, @PathVariable month: Int) =
        file(service.balanceTemplate(actor, year, month),
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
            "previous-dues-$year-$month.xlsx")

    @PostMapping("/{year}/{month}/balances")
    fun uploadBalances(
        @CurrentUserId actor: String, @PathVariable year: Int, @PathVariable month: Int,
        @RequestParam version: Long, @RequestParam file: org.springframework.web.multipart.MultipartFile
    ): ResponseEntity<ApiResponse<BillMonthView>> = ok(service.uploadBalances(actor, year, month, version, file), "Balances imported")

    @PostMapping("/{year}/{month}/finalize")
    fun finalizeMonth(
        @CurrentUserId actor: String, @PathVariable year: Int, @PathVariable month: Int,
        @RequestBody(required = false) request: FinalizeRequest?
    ): ResponseEntity<ApiResponse<BillMonthView>> = ok(service.finalizeMonth(actor, year, month, request?.version), "Finalized")

    @PostMapping("/{year}/{month}/reopen")
    fun reopenMonth(
        @CurrentUserId actor: String, @PathVariable year: Int, @PathVariable month: Int,
        @RequestBody request: ReopenRequest
    ): ResponseEntity<ApiResponse<BillMonthView>> = ok(service.reopenMonth(actor, year, month, request.reason), "Reopened")

    @GetMapping("/{year}/{month}/audit")
    fun audit(@CurrentUserId actor: String, @PathVariable year: Int, @PathVariable month: Int): ResponseEntity<ApiResponse<List<AuditEntry>>> =
        ok(service.audit(actor, year, month))

    @GetMapping("/{year}/{month}/report.pdf")
    fun pdf(
        @CurrentUserId actor: String, @PathVariable year: Int, @PathVariable month: Int, @RequestParam hostel: String
    ): ResponseEntity<ByteArray> {
        val report = service.reportData(actor, year, month, hostel(hostel))
        return file(MessBillPdfRenderer.render(report), MediaType.APPLICATION_PDF, filename(report.hostel, year, month, report.finalized, "pdf"))
    }

    @GetMapping("/{year}/{month}/report.xlsx")
    fun xlsx(
        @CurrentUserId actor: String, @PathVariable year: Int, @PathVariable month: Int, @RequestParam hostel: String
    ): ResponseEntity<ByteArray> {
        val report = service.reportData(actor, year, month, hostel(hostel))
        return file(
            MessBillExcelRenderer.render(report),
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
            filename(report.hostel, year, month, report.finalized, "xlsx")
        )
    }

    private fun hostel(value: String): Hostel =
        Hostel.entries.firstOrNull { it.name.equals(value.trim(), ignoreCase = true) }
            ?: throw ValidationException("hostel must be POTHIGAI or KAVERI")

    private fun filename(hostel: Hostel, year: Int, month: Int, finalized: Boolean, ext: String) =
        "mess-bill-${hostel.name.lowercase()}-$year-${month.toString().padStart(2, '0')}${if (finalized) "" else "-draft"}.$ext"

    private fun file(bytes: ByteArray, type: MediaType, name: String): ResponseEntity<ByteArray> =
        ResponseEntity.ok()
            .header("Content-Disposition", "attachment; filename=\"$name\"")
            .cacheControl(CacheControl.noStore())
            .contentType(type)
            .body(bytes)

    private fun <T> ok(data: T, message: String? = null): ResponseEntity<ApiResponse<T>> =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse(success = true, message = message, data = data))
}
