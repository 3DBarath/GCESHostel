package com.barath.gceshostelserver.controller

import com.barath.gceshostelserver.dto.ForgotPasswordRequest
import com.barath.gceshostelserver.dto.ResetPasswordRequest
import com.barath.gceshostelserver.service.AuthService
import com.fasterxml.jackson.databind.ObjectMapper
import org.junit.jupiter.api.Test
import org.mockito.Mockito.doNothing
import org.mockito.Mockito.doThrow
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.http.MediaType
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@WebMvcTest(controllers = [AuthController::class])
@AutoConfigureMockMvc(addFilters = false)
class ForgotPasswordTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    @MockitoBean
    private lateinit var authService: AuthService

    // Mock other dependencies required by AuthController
    @MockitoBean
    private lateinit var jwtUtils: com.barath.gceshostelserver.security.JwtUtils

    @MockitoBean
    private lateinit var refreshTokenRepository: com.barath.gceshostelserver.repository.RefreshTokenRepository

    @MockitoBean
    private lateinit var userRepository: com.barath.gceshostelserver.repository.UserRepository

    @MockitoBean
    private lateinit var sessionRepository: com.barath.gceshostelserver.repository.SessionRepository

    @Test
    fun `forgotPassword returns OK when email is valid`() {
        val request = ForgotPasswordRequest(email = "test@example.com")

        doNothing().`when`(authService).forgotPassword(request.email)

        mockMvc.perform(
            post("/api/auth/forgot-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.message").value("Password reset link sent to your email"))
    }

    @Test
    fun `forgotPassword returns BAD_REQUEST when email not found`() {
        val request = ForgotPasswordRequest(email = "unknown@example.com")

        doThrow(RuntimeException("User not found")).`when`(authService).forgotPassword(request.email)

        mockMvc.perform(
            post("/api/auth/forgot-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.message").value("User not found"))
    }

    @Test
    fun `resetPassword returns OK when token is valid`() {
        val request = ResetPasswordRequest(token = "valid-token", newPassword = "new-password")

        doNothing().`when`(authService).resetPassword(request.token, request.newPassword)

        mockMvc.perform(
            post("/api/auth/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.message").value("Password reset successfully"))
    }

    @Test
    fun `resetPassword returns BAD_REQUEST when token is invalid`() {
        val request = ResetPasswordRequest(token = "invalid-token", newPassword = "new-password")

        doThrow(RuntimeException("Invalid token")).`when`(authService).resetPassword(request.token, request.newPassword)

        mockMvc.perform(
            post("/api/auth/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.message").value("Invalid token"))
    }
}
