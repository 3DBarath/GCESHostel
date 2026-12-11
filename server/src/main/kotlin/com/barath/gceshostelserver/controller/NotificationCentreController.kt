package com.barath.gceshostelserver.controller

import com.barath.common.dto.ApiResponse
import com.barath.gceshostelserver.security.CurrentUserId
import com.barath.gceshostelserver.service.FCMService
import com.barath.gceshostelserver.service.notifications.AudiencePreview
import com.barath.gceshostelserver.service.notifications.AudienceRequest
import com.barath.gceshostelserver.service.notifications.InboxPage
import com.barath.gceshostelserver.service.notifications.MessageDetail
import com.barath.gceshostelserver.service.notifications.MessagePage
import com.barath.gceshostelserver.service.notifications.NOTIFICATION_CATEGORIES
import com.barath.gceshostelserver.service.notifications.NOTIFICATION_DEEP_LINKS
import com.barath.gceshostelserver.service.notifications.NOTIFICATION_GROUPS
import com.barath.gceshostelserver.service.notifications.NotificationCentreService
import com.barath.gceshostelserver.service.notifications.RecipientCandidate
import com.barath.gceshostelserver.service.notifications.SendRequest
import com.barath.gceshostelserver.service.notifications.SendResult
import org.springframework.http.CacheControl
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

data class NotificationOptions(
    val categories: List<String>,
    val deepLinks: List<String>,
    val groups: List<String>,
    val pushConfigured: Boolean
)

data class UnreadCount(val unread: Int)

@RestController
class NotificationCentreController(
    private val service: NotificationCentreService,
    private val fcmService: FCMService
) {

    // ── Office (STAFF_ADMIN, DEV_ADMIN) ─────────────────────────────────

    @GetMapping("/api/office/notifications/options")
    fun options(@CurrentUserId actor: String): ResponseEntity<ApiResponse<NotificationOptions>> {
        service.requireOffice(actor)
        return ok(NotificationOptions(NOTIFICATION_CATEGORIES.toList(), NOTIFICATION_DEEP_LINKS.toList(), NOTIFICATION_GROUPS.toList(), fcmService.isPushConfigured()))
    }

    @GetMapping("/api/office/notifications/students")
    fun students(
        @CurrentUserId actor: String,
        @RequestParam(required = false) q: String?,
        @RequestParam(required = false) group: String?,
        @RequestParam(required = false) hostel: String?,
        @RequestParam(required = false) year: Int?,
        @RequestParam(required = false) dept: String?
    ): ResponseEntity<ApiResponse<List<RecipientCandidate>>> =
        ok(service.searchStudents(actor, q, AudienceRequest(group = group, hostel = hostel, year = year, dept = dept)))

    @PostMapping("/api/office/notifications/preview")
    fun preview(@CurrentUserId actor: String, @RequestBody audience: AudienceRequest): ResponseEntity<ApiResponse<AudiencePreview>> =
        ok(service.preview(actor, audience))

    @PostMapping("/api/office/notifications/send")
    fun send(@CurrentUserId actor: String, @RequestBody request: SendRequest): ResponseEntity<ApiResponse<SendResult>> {
        val result = service.send(actor, request)
        return ok(result, if (result.duplicate) "This message was already sent" else "Message created")
    }

    @GetMapping("/api/office/notifications/messages")
    fun history(
        @CurrentUserId actor: String,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ): ResponseEntity<ApiResponse<MessagePage>> = ok(service.history(actor, page, size))

    @GetMapping("/api/office/notifications/messages/{id}")
    fun detail(@CurrentUserId actor: String, @PathVariable id: Long): ResponseEntity<ApiResponse<MessageDetail>> =
        ok(service.detail(actor, id))

    @PostMapping("/api/office/notifications/messages/{id}/retry")
    fun retry(@CurrentUserId actor: String, @PathVariable id: Long): ResponseEntity<ApiResponse<MessageDetail>> =
        ok(service.retry(actor, id), "Tried again")

    // ── The signed-in user's own inbox ──────────────────────────────────

    @GetMapping("/api/me/notifications")
    fun inbox(
        @CurrentUserId user: String,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ): ResponseEntity<ApiResponse<InboxPage>> = ok(service.inbox(user, page, size))

    @GetMapping("/api/me/notifications/unread-count")
    fun unread(@CurrentUserId user: String): ResponseEntity<ApiResponse<UnreadCount>> = ok(UnreadCount(service.unreadCount(user)))

    @PostMapping("/api/me/notifications/{id}/read")
    fun read(@CurrentUserId user: String, @PathVariable id: Long): ResponseEntity<ApiResponse<UnreadCount>> =
        ok(UnreadCount(service.markRead(user, id)))

    @PostMapping("/api/me/notifications/read-all")
    fun readAll(@CurrentUserId user: String): ResponseEntity<ApiResponse<UnreadCount>> = ok(UnreadCount(service.markAllRead(user)))

    private fun <T> ok(data: T, message: String? = null): ResponseEntity<ApiResponse<T>> =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse(success = true, message = message, data = data))
}
