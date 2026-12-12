package com.barath.gceshostelserver.controller

import com.barath.common.dto.ApiResponse
import com.barath.gceshostelserver.security.CurrentUserId
import com.barath.gceshostelserver.service.appsettings.MessReductionExtraRequestService
import com.barath.gceshostelserver.service.appsettings.MessReductionExtraRequestService.DecisionRequest
import com.barath.gceshostelserver.service.appsettings.MessReductionExtraRequestService.DecisionResult
import com.barath.gceshostelserver.service.appsettings.MessReductionExtraRequestService.ExtraRequestView
import org.springframework.http.CacheControl
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

/**
 * Mess Reduction administration in GCES Office. Any signed-in staff member may
 * ask whether they have access; the service allows the rest only to the person
 * holding the Mess Reduction administrator assignment.
 */
@RestController
class MessReductionOfficeController(private val extraRequests: MessReductionExtraRequestService) {

    @GetMapping("/api/office/mess-reduction/access")
    fun access(@CurrentUserId actor: String): ResponseEntity<ApiResponse<Map<String, Boolean>>> =
        ok(mapOf("extraRequests" to extraRequests.canDecide(actor)))

    @GetMapping("/api/office/mess-reduction/extra-requests")
    fun list(@CurrentUserId actor: String, @RequestParam(required = false) status: String?): ResponseEntity<ApiResponse<List<ExtraRequestView>>> =
        ok(extraRequests.list(actor, status))

    @PostMapping("/api/office/mess-reduction/extra-requests/decisions")
    fun decide(@CurrentUserId actor: String, @RequestBody request: DecisionRequest): ResponseEntity<ApiResponse<DecisionResult>> {
        val result = extraRequests.decide(actor, request)
        val verb = if (request.decision.equals("APPROVE", true)) "approved" else "rejected"
        val msg = "${result.decided.size} request(s) $verb" + if (result.skipped.isNotEmpty()) ", ${result.skipped.size} skipped" else ""
        return ok(result, msg)
    }

    private fun <T> ok(data: T, message: String = "OK"): ResponseEntity<ApiResponse<T>> =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse(success = true, message = message, data = data))
}
