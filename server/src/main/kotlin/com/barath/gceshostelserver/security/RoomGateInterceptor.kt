package com.barath.gceshostelserver.security

import com.barath.gceshostelserver.service.rooms.RoomRecordService
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.springframework.security.authentication.AnonymousAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component
import org.springframework.web.servlet.HandlerInterceptor

/**
 * Blocks the hostel app's features for a student who has not given a mobile number, or who must give a room number for the
 * open academic period (after a promotion, a new admission, a correction request, or an
 * expired "no room yet" declaration). Enforced here, on the server, so an old app
 * version, a restarted app or an old session cannot get around it.
 *
 * Sign-in, session, profile, onboarding, the room screen itself and the notification
 * inbox stay available. Staff are never blocked.
 */
@Component
class RoomGateInterceptor(
    private val rooms: RoomRecordService,
    private val contacts: com.barath.gceshostelserver.service.StudentContactService
) : HandlerInterceptor {

    private val log = LoggerFactory.getLogger(RoomGateInterceptor::class.java)

    override fun preHandle(request: HttpServletRequest, response: HttpServletResponse, handler: Any): Boolean {
        val path = request.requestURI.removePrefix(request.contextPath)
        if (!path.startsWith("/api/") || isAllowed(path, request.method)) return true
        val auth = SecurityContextHolder.getContext().authentication
        if (auth == null || !auth.isAuthenticated || auth is AnonymousAuthenticationToken) return true
        val userId = auth.principal as? String ?: return true
        // The mobile number first (asked once), then the room number for the open period.
        if (check(path, "Phone") { contacts.isPhoneRequired(userId) }) {
            return refuse(response, "PHONE_REQUIRED", "Add your mobile number in the hostel app to continue.")
        }
        if (check(path, "Room") { rooms.isRoomUpdateRequired(userId) }) {
            return refuse(response, "ROOM_UPDATE_REQUIRED", "Update your room number in the hostel app to continue.")
        }
        return true
    }

    private fun check(path: String, what: String, test: () -> Boolean): Boolean = try {
        test()
    } catch (e: Exception) {
        // Never lock students out because of a fault in this check: let the request through,
        // but as an error, so a broken gate is noticed instead of silently doing nothing.
        log.error("{} gate check failed for a request to {}; the request was let through", what, path, e)
        false
    }

    private fun refuse(response: HttpServletResponse, code: String, message: String): Boolean {
        response.status = 428 // Precondition Required
        response.contentType = "application/json"
        response.setHeader("Cache-Control", "no-store")
        response.writer.write("""{"success":false,"code":"$code","message":"$message"}""")
        return false
    }

    private fun isAllowed(path: String, method: String): Boolean =
        ALLOWED_PREFIXES.any { path == it || path.startsWith("$it/") } ||
            (method == "GET" && (path == "/api/announcement" || path == "/api/announcement/paged"))

    companion object {
        private val ALLOWED_PREFIXES = listOf(
            "/api/login",
            "/api/auth",                 // refresh, logout, system status, password reset, onboarding, SSO tickets
            "/api/user/me",
            "/api/user/fcm-token",
            "/api/student/room",
            "/api/student/contact",
            "/api/me/notifications",
            "/api/admin/manage/complete-profile",
            "/api/admin/manage/profile-status",
            "/api/update-config",
            "/api/debug/version",
            "/api/debug/alive"
        )
    }
}
