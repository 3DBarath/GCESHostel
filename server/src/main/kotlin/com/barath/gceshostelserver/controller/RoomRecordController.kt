package com.barath.gceshostelserver.controller

import com.barath.common.dto.ApiResponse
import com.barath.gceshostelserver.security.CurrentUserId
import com.barath.gceshostelserver.service.billing.Hostel
import com.barath.gceshostelserver.service.notifications.NotificationCentreService
import com.barath.gceshostelserver.service.rooms.CorrectionRequest
import com.barath.gceshostelserver.service.rooms.OfficeRoomRequest
import com.barath.gceshostelserver.service.rooms.OpenPeriodRequest
import com.barath.gceshostelserver.service.rooms.PeriodView
import com.barath.gceshostelserver.service.rooms.RoomListView
import com.barath.gceshostelserver.service.rooms.RoomNotice
import com.barath.gceshostelserver.service.rooms.RoomRecordService
import com.barath.gceshostelserver.service.rooms.RoomRecordView
import com.barath.gceshostelserver.service.rooms.RoomStatusView
import com.barath.gceshostelserver.service.rooms.StudentRoomRequest
import com.barath.gceshostelserver.service.rooms.UpdatePeriodRequest
import org.slf4j.LoggerFactory
import org.springframework.http.CacheControl
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

/**
 * Room numbers per academic period: the student's own room screen and the office's Rooms view.
 * The office routes are limited to STAFF_ADMIN and DEV_ADMIN in SecurityConfig and again in the service.
 */
@RestController
class RoomRecordController(
    private val rooms: RoomRecordService,
    private val notifications: NotificationCentreService
) {
    private val log = LoggerFactory.getLogger(RoomRecordController::class.java)

    // ── Student ──────────────────────────────────────────────────────────

    @GetMapping("/api/student/room")
    fun myRoom(@CurrentUserId user: String): ResponseEntity<ApiResponse<RoomStatusView>> = ok(rooms.status(user))

    @PutMapping("/api/student/room")
    fun submitRoom(@CurrentUserId user: String, @RequestBody request: StudentRoomRequest): ResponseEntity<ApiResponse<RoomStatusView>> =
        ok(rooms.studentSubmit(user, request), "Room details saved")

    // ── Office ───────────────────────────────────────────────────────────

    @GetMapping("/api/office/rooms/periods")
    fun periods(@CurrentUserId actor: String, @RequestParam(required = false) hostel: String?): ResponseEntity<ApiResponse<List<PeriodView>>> =
        ok(rooms.periods(actor, hostel?.let { h -> Hostel.entries.firstOrNull { it.name == h } }))

    @PostMapping("/api/office/rooms/periods")
    fun openPeriod(@CurrentUserId actor: String, @RequestBody request: OpenPeriodRequest): ResponseEntity<ApiResponse<PeriodView>> {
        val (period, notice) = rooms.openPeriodByOffice(actor, request)
        notice?.let { send(actor, it) }
        return ok(period, "Room collection started for ${period.label}")
    }

    @PutMapping("/api/office/rooms/periods/{id}")
    fun updatePeriod(@CurrentUserId actor: String, @PathVariable id: Long, @RequestBody request: UpdatePeriodRequest): ResponseEntity<ApiResponse<PeriodView>> =
        ok(rooms.updatePeriod(actor, id, request), "Period saved")

    @GetMapping("/api/office/rooms/students")
    fun list(
        @CurrentUserId actor: String,
        @RequestParam hostel: String,
        @RequestParam(required = false) periodId: Long?,
        @RequestParam(required = false) recentDays: Int?
    ): ResponseEntity<ApiResponse<RoomListView>> = ok(rooms.list(actor, hostel, periodId, recentDays))

    @GetMapping("/api/office/rooms/students/{studentId}/history")
    fun history(@CurrentUserId actor: String, @PathVariable studentId: String): ResponseEntity<ApiResponse<List<RoomRecordView>>> =
        ok(rooms.history(actor, studentId))

    @PutMapping("/api/office/rooms/students/{studentId}")
    fun record(@CurrentUserId actor: String, @PathVariable studentId: String, @RequestBody request: OfficeRoomRequest): ResponseEntity<ApiResponse<RoomStatusView>> =
        ok(rooms.officeRecord(actor, studentId, request), "Room details saved")

    @PostMapping("/api/office/rooms/students/{studentId}/correction-request")
    fun requestCorrection(@CurrentUserId actor: String, @PathVariable studentId: String, @RequestBody request: CorrectionRequest): ResponseEntity<ApiResponse<RoomStatusView>> {
        val notice = rooms.requestCorrection(actor, studentId, request)
        send(actor, notice)
        return ok(rooms.status(studentId), "Correction requested")
    }

    /** The record is already saved; a failed notice is logged and visible in the notification history, never rolled back. */
    private fun send(actor: String, notice: RoomNotice) {
        try {
            notifications.sendRoomNotice(actor, notice)
        } catch (e: Exception) {
            log.warn("Room notice {} could not be created: {}", notice.dedupeKey, e.message)
        }
    }

    private fun <T> ok(data: T, message: String? = null): ResponseEntity<ApiResponse<T>> =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse(success = true, message = message, data = data))
}
