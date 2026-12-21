package com.barath.gceshostelserver.controller

import com.barath.common.dto.ApiResponse
import com.barath.gceshostelserver.security.CurrentUserId
import com.barath.gceshostelserver.service.lifecycle.StayAuditView
import com.barath.gceshostelserver.service.lifecycle.StayCorrectionRequest
import com.barath.gceshostelserver.service.lifecycle.StayListView
import com.barath.gceshostelserver.service.lifecycle.StayView
import com.barath.gceshostelserver.service.lifecycle.StudentLifecycleService
import org.springframework.http.CacheControl
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

/**
 * Hostel stays for the office: who joined and left, when, and why, with
 * corrections and their history. Limited to STAFF_ADMIN and DEV_ADMIN in
 * SecurityConfig (the office routes) and again in the service.
 */
@RestController
class HostelStayController(private val lifecycle: StudentLifecycleService) {

    @GetMapping("/api/office/student-archive")
    fun archive(@CurrentUserId actor: String) = ok(lifecycle.archive(actor))

    @GetMapping("/api/office/stays")
    fun list(
        @CurrentUserId actor: String,
        @RequestParam(required = false) filter: String?,
        @RequestParam(required = false) month: String?,
        @RequestParam(required = false) q: String?
    ): ResponseEntity<ApiResponse<StayListView>> = ok(lifecycle.list(actor, filter, month, q))

    @GetMapping("/api/office/stays/{id}/history")
    fun history(@CurrentUserId actor: String, @PathVariable id: Long): ResponseEntity<ApiResponse<List<StayAuditView>>> =
        ok(lifecycle.history(actor, id))

    @PutMapping("/api/office/stays/{id}")
    fun correct(@CurrentUserId actor: String, @PathVariable id: Long, @RequestBody request: StayCorrectionRequest): ResponseEntity<ApiResponse<StayView>> =
        ok(lifecycle.correct(actor, id, request), "Hostel stay corrected")

    private fun <T> ok(data: T, message: String = "OK"): ResponseEntity<ApiResponse<T>> =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse(success = true, message = message, data = data))
}
