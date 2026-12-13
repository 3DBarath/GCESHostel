package com.barath.gceshostelserver.controller

import com.barath.common.data.AdminLevel
import com.barath.gceshostelserver.security.JwtUtils
import com.barath.gceshostelserver.service.RoleService
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

data class RoleUpdateRequest(
    val targetUserId: String,
    val newRole: AdminLevel
)

@RestController
@RequestMapping("/api/admin/roles")
class AdminRoleController(
    private val roleService: RoleService,
    private val jwtUtils: JwtUtils
) {

    @PutMapping("/update")
    fun updateRole(
        @RequestHeader("Authorization") authHeader: String,
        @Valid @RequestBody request: RoleUpdateRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<Any> {
        val token = authHeader.replace("Bearer ", "")
        if (!jwtUtils.validateToken(token)) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build()

        val requesterId = jwtUtils.getUserIdFromToken(token)

        // Refusals (PermissionDeniedException, ValidationException) reach the global handler as 403/400.
        roleService.changeUserRole(
            requesterId = requesterId,
            targetUserId = request.targetUserId,
            newRole = request.newRole,
            ipAddress = httpRequest.remoteAddr
        )
        return ResponseEntity.ok(mapOf("message" to "Role updated successfully"))
    }
}
