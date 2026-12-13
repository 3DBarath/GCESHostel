package com.barath.gceshostelserver.controller

import com.barath.common.dto.ApiResponse
import com.barath.gceshostelserver.security.CurrentUserId
import com.barath.gceshostelserver.service.messreduction.MessReductionCallException
import com.barath.gceshostelserver.service.messreduction.MessReductionGateway
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * A new or resubmitted request, as the app sends it. Mess Reduction validates every field
 * and takes the year and room from the hostel records, so the app does not send them.
 */
data class MrRequestBody(
    val leaveDate: String? = null,
    val leaveTime: String? = null,
    val arrivalDate: String? = null,
    val arrivalTime: String? = null,
    val reason: String? = null,
    val additionalRemarks: String? = null
)

data class MrProfileBody(val phoneNo: String? = null, val rollNo: String? = null)

data class MrExtraBody(val reason: String? = null)

/**
 * Mess Reduction for students in the GCES Hostel app. Students only (see SecurityConfig);
 * the student is always the one signed in. See [MessReductionGateway].
 */
@RestController
@RequestMapping("/api/mess-reduction")
class MessReductionStudentController(
    private val gateway: MessReductionGateway,
    private val jdbc: NamedParameterJdbcTemplate,
    private val objectMapper: ObjectMapper
) {

    /** Everything the Mess Reduction screen shows: profile, requests, limits and extra-request state. */
    @GetMapping("/overview")
    fun overview(@CurrentUserId userId: String): ResponseEntity<ApiResponse<JsonNode>> {
        val session = gateway.session(userId)
        val out = objectMapper.createObjectNode()
        out.set<JsonNode>("student", gateway.call(userId, "GET", "/api/student-form/Student/{sid}"))
        out.set<JsonNode>("limits", gateway.call(userId, "GET", "/api/student-form/limits/{sid}"))
        out.set<JsonNode>("extraRequests", gateway.call(userId, "GET", "/api/student-form/extra-submission/{sid}"))
        out.put("onboardingRequired", session.onboardingRequired)
        out.put("holidayDeductionDays", setting("HOLIDAY_DEDUCTION_DAYS", 3))
        return ResponseEntity.ok(ApiResponse.success("Mess Reduction", out))
    }

    /** First-time setup: phone number (and roll number when it is not known yet). */
    @PostMapping("/profile")
    fun completeProfile(@CurrentUserId userId: String, @RequestBody body: MrProfileBody): ResponseEntity<ApiResponse<JsonNode>> {
        val res = gateway.call(userId, "POST", "/api/student/complete-profile", mapOf("phoneNo" to body.phoneNo, "rollNo" to body.rollNo))
        gateway.forget(userId) // the next session reports the completed setup
        return ResponseEntity.ok(ApiResponse.success(res?.path("message")?.asText() ?: "Profile completed", res))
    }

    @PostMapping("/requests")
    fun submit(@CurrentUserId userId: String, @RequestBody body: MrRequestBody): ResponseEntity<ApiResponse<JsonNode>> =
        ResponseEntity.ok(ApiResponse.success("Request submitted", gateway.call(userId, "POST", "/api/student-form/StudentForm/{sid}", body)))

    /** One request with its approval progress and history. */
    @GetMapping("/requests/{formId}")
    fun detail(@CurrentUserId userId: String, @PathVariable formId: Long): ResponseEntity<ApiResponse<JsonNode>> {
        val out = objectMapper.createObjectNode()
        out.set<JsonNode>("tracking", gateway.call(userId, "GET", "/api/student-form/StudentForm/{sid}/$formId/tracking"))
        out.set<JsonNode>("history", try {
            gateway.call(userId, "GET", "/api/student-form/StudentForm/{sid}/$formId/history")
        } catch (e: MessReductionCallException) {
            objectMapper.createArrayNode() // an expired request keeps its tracking but not its history
        })
        return ResponseEntity.ok(ApiResponse.success("Request", out))
    }

    @PostMapping("/requests/{formId}/resubmit")
    fun resubmit(@CurrentUserId userId: String, @PathVariable formId: Long, @RequestBody body: MrRequestBody): ResponseEntity<ApiResponse<JsonNode>> =
        ResponseEntity.ok(ApiResponse.success("Request resubmitted", gateway.call(userId, "POST", "/api/student-form/StudentForm/{sid}/$formId/resubmit", body)))

    @DeleteMapping("/requests/{formId}")
    fun delete(@CurrentUserId userId: String, @PathVariable formId: Long): ResponseEntity<ApiResponse<JsonNode>> {
        val res = gateway.call(userId, "DELETE", "/api/student-form/StudentForm/{sid}/$formId")
        return ResponseEntity.ok(ApiResponse.success(res?.path("message")?.asText() ?: "Request deleted", res))
    }

    /** Ask the office for one more submission today. */
    @PostMapping("/extra-submission")
    fun extraSubmission(@CurrentUserId userId: String, @RequestBody body: MrExtraBody): ResponseEntity<ApiResponse<JsonNode>> =
        ResponseEntity.ok(ApiResponse.success("Request sent", gateway.call(userId, "POST", "/api/student-form/extra-submission/{sid}", mapOf("reason" to body.reason))))

    @ExceptionHandler(MessReductionCallException::class)
    fun refused(e: MessReductionCallException): ResponseEntity<ApiResponse<Nothing>> =
        ResponseEntity.status(e.status).body(ApiResponse.error(e.message ?: "Mess Reduction refused the request."))

    private fun setting(key: String, default: Int): Int = try {
        jdbc.query("SELECT setting_value FROM mr_system_settings WHERE setting_key = :k", MapSqlParameterSource("k", key)) { rs, _ -> rs.getString(1) }
            .firstOrNull()?.trim()?.toIntOrNull()?.coerceAtLeast(0) ?: default
    } catch (e: Exception) {
        default
    }
}
