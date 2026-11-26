package com.barath.gceshostelserver.controller

import com.barath.common.dto.ApiResponse
import com.barath.common.dto.AuthResponse
import com.barath.common.dto.RefreshTokenRequest
import com.barath.gceshostelserver.dto.ForgotPasswordRequest
import com.barath.gceshostelserver.dto.ResetPasswordRequest
import com.barath.gceshostelserver.security.CurrentUserId
import com.barath.gceshostelserver.service.AuthService
import com.barath.gceshostelserver.service.SsoTicketService
import org.springframework.http.CacheControl
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import jakarta.validation.Valid
import org.springframework.beans.factory.annotation.Value
import java.util.concurrent.TimeUnit

@RestController
@RequestMapping("/api/auth")
class AuthController(
    private val authService: AuthService,
    private val ssoTicketService: SsoTicketService,
    @Value("\${app.verification-api-key}") private val verificationApiKey: String
) {

    @PostMapping("/sso-ticket")
    fun issueSsoTicket(@CurrentUserId userId: String): ResponseEntity<ApiResponse<String>> {
        val ticket = ssoTicketService.issueTicket(userId)
        return ResponseEntity.ok(ApiResponse(success = true, data = ticket))
    }


    @GetMapping("/system/status")
    fun getSystemStatus() = ResponseEntity.ok()
        .cacheControl(CacheControl.maxAge(5, TimeUnit.MINUTES))
        .body(authService.getSystemStatus())

    @PostMapping("/refresh")
    fun refreshToken(@Valid @RequestBody request: RefreshTokenRequest): ResponseEntity<AuthResponse> {
        val result = authService.refreshToken(request)
        val status = if (result.success) HttpStatus.OK else HttpStatus.UNAUTHORIZED
        return ResponseEntity.status(status).body(result)
    }

    @PostMapping("/logout")
    fun logout(@CurrentUserId userId: String): ResponseEntity<AuthResponse> {
        authService.logout(userId)
        return ResponseEntity.ok(AuthResponse(success = true, message = "Logged out successfully"))
    }

    @PostMapping("/forgot-password")
    fun forgotPassword(@Valid @RequestBody request: ForgotPasswordRequest): ResponseEntity<AuthResponse> {
        authService.forgotPassword(request.email, request.platform)
        return ResponseEntity.ok(AuthResponse(success = true, message = "Password reset link sent to your email"))
    }

    @PostMapping("/reset-password")
    fun resetPassword(@Valid @RequestBody request: ResetPasswordRequest): ResponseEntity<AuthResponse> {
        authService.resetPassword(request.token, request.newPassword)
        return ResponseEntity.ok(AuthResponse(success = true, message = "Password reset successfully"))
    }

    @PostMapping("/verify-details")
    fun verifyDetails(
        @RequestHeader(value = "X-Api-Key", required = false) apiKey: String?,
        @Valid @RequestBody request: com.barath.common.dto.VerifyStudentRequest
    ): ResponseEntity<Boolean> {
        if (apiKey == null || apiKey != verificationApiKey) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(false)
        }
        val result = authService.verifyStudentDetails(request)
        return ResponseEntity.ok(result)
    }

    @GetMapping("/student-details")
    fun getStudentDetails(
        @RequestHeader(value = "X-Api-Key", required = false) apiKey: String?,
        @RequestParam identifier: String
    ): ResponseEntity<Map<String, Any?>> {
        if (apiKey == null || apiKey != verificationApiKey) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build()
        }
        val details = authService.getStudentDetailsForExternal(identifier)
            ?: return ResponseEntity.notFound().build()
        return ResponseEntity.ok(details)
    }
}

