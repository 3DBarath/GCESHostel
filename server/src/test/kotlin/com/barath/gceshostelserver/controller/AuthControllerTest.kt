package com.barath.gceshostelserver.controller

import com.barath.common.dto.RefreshTokenRequest
import com.barath.gceshostelserver.config.WebConfig
import com.barath.gceshostelserver.data.entity.SessionEntity
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.entity.RefreshTokenEntity
import com.barath.gceshostelserver.repository.RefreshTokenRepository
import com.barath.gceshostelserver.repository.SessionRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.security.JwtUtils
import com.barath.gceshostelserver.security.SecurityService
import com.barath.gceshostelserver.service.UserDisableService
import com.fasterxml.jackson.databind.ObjectMapper
import org.junit.jupiter.api.Test
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.mockito.kotlin.any
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.context.annotation.ComponentScan
import org.springframework.context.annotation.FilterType
import org.springframework.http.MediaType
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.time.LocalDateTime
import java.util.*

@WebMvcTest(
    controllers = [AuthController::class],
    excludeFilters = [
        ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = [WebConfig::class])
    ]
)
@AutoConfigureMockMvc(addFilters = false)
class AuthControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    @MockitoBean
    private lateinit var jwtUtils: JwtUtils

    @MockitoBean
    private lateinit var refreshTokenRepository: RefreshTokenRepository

    @MockitoBean
    private lateinit var userRepository: UserRepository

    @MockitoBean
    private lateinit var sessionRepository: SessionRepository

    // Mock beans required by SecurityConfig or other potential auto-configured components
    // even if not directly used in AuthController to prevent load context failure
    @MockitoBean
    private lateinit var securityService: SecurityService

    @MockitoBean
    private lateinit var userDisableService: UserDisableService

    private val validToken = "valid.jwt.token"
    private val authHeader = "Bearer $validToken"
    private val userId = "user-123"

    // --------------------------------------------------------------------------------
    // 1. Refresh Token Tests
    // --------------------------------------------------------------------------------

    @Test
    fun `refreshToken executes successfully when token is valid`() {
        // Arrange
        val request = RefreshTokenRequest(refreshToken = "valid-refresh-token")
        val refreshTokenEntity = RefreshTokenEntity(
            token = request.refreshToken,
            userId = userId,
            expiresAt = LocalDateTime.now().plusDays(1),
            isRevoked = false
        )
        val sessionEntity = SessionEntity(
            sessionId = "session-123",
            userId = userId,
            deviceId = "test-device",
            accessToken = "old-access-token",
            isActive = true
        )
        val studentEntity = StudentEntity(
            id = userId,
            name = "Test Student",
            gender = "Male",
            dept = "CSE",
            year = 3,
            admin_level = "NONE"
        )
        val newAccessToken = "new.access.token"

        `when`(refreshTokenRepository.findByToken(request.refreshToken)).thenReturn(refreshTokenEntity)
        `when`(userRepository.findById(userId)).thenReturn(Optional.of(studentEntity))
        `when`(sessionRepository.findByUserIdAndIsActive(userId, true)).thenReturn(listOf(sessionEntity))
        `when`(jwtUtils.generateToken(userId, "NONE", "session-123")).thenReturn(newAccessToken)

        // Act & Assert
        mockMvc.perform(
            post("/api/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.token").value(newAccessToken))
            .andExpect(jsonPath("$.message").value("Token refreshed successfully"))

        verify(refreshTokenRepository).revokeToken(request.refreshToken)
        verify(refreshTokenRepository).save(any<RefreshTokenEntity>())
    }

    @Test
    fun `refreshToken fails when token is invalid (not found)`() {
        val request = RefreshTokenRequest(refreshToken = "invalid-token")
        `when`(refreshTokenRepository.findByToken(request.refreshToken)).thenReturn(null)

        mockMvc.perform(
            post("/api/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.message").value("Invalid refresh token"))
    }

    @Test
    fun `refreshToken fails when token is expired`() {
        val request = RefreshTokenRequest(refreshToken = "expired-token")
        val expiredEntity = RefreshTokenEntity(
            token = request.refreshToken,
            userId = userId,
            expiresAt = LocalDateTime.now().minusDays(1), // Expired
            isRevoked = false
        )
        `when`(refreshTokenRepository.findByToken(request.refreshToken)).thenReturn(expiredEntity)

        mockMvc.perform(
            post("/api/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.message").value("Refresh token expired"))
    }

    @Test
    fun `refreshToken fails when token is revoked`() {
        val request = RefreshTokenRequest(refreshToken = "revoked-token")
        val revokedEntity = RefreshTokenEntity(
            token = request.refreshToken,
            userId = userId,
            expiresAt = LocalDateTime.now().plusDays(1),
            isRevoked = true // Revoked
        )
        `when`(refreshTokenRepository.findByToken(request.refreshToken)).thenReturn(revokedEntity)

        mockMvc.perform(
            post("/api/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.message").value("Refresh token has been revoked"))
    }

    @Test
    fun `refreshToken fails when no active session exists`() {
        val request = RefreshTokenRequest(refreshToken = "valid-token-no-session")
        val refreshTokenEntity = RefreshTokenEntity(
            token = request.refreshToken,
            userId = userId,
            expiresAt = LocalDateTime.now().plusDays(1),
            isRevoked = false
        )

        `when`(refreshTokenRepository.findByToken(request.refreshToken)).thenReturn(refreshTokenEntity)
        // User exists but has no active session
        `when`(userRepository.findById(userId)).thenReturn(
            Optional.of(
                StudentEntity(
                    id = userId,
                    name = "Test",
                    gender = "M",
                    dept = "IT",
                    year = 1
                )
            )
        )
        `when`(sessionRepository.findByUserIdAndIsActive(userId, true)).thenReturn(emptyList())

        mockMvc.perform(
            post("/api/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.message").value("Session expired or revoked"))
    }

    // --------------------------------------------------------------------------------
    // 2. Logout Tests
    // --------------------------------------------------------------------------------

    @Test
    fun `logout executes successfully with valid token`() {
        `when`(jwtUtils.validateToken(validToken)).thenReturn(true)
        `when`(jwtUtils.getUserIdFromToken(validToken)).thenReturn(userId)

        val studentEntity = StudentEntity(
            id = userId,
            name = "Test",
            gender = "M",
            dept = "CSE",
            year = 1,
            password = "encodedPassword",
            admin_level = "NONE"
        )
        `when`(userRepository.findById(userId)).thenReturn(Optional.of(studentEntity))

        mockMvc.perform(
            post("/api/auth/logout")
                .header("Authorization", authHeader)
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.message").value("Logged out successfully"))

        verify(refreshTokenRepository).deleteByUserId(userId)
        // Verify FCM token clearing logic if applicable
        verify(userRepository).save(org.mockito.Mockito.any(com.barath.gceshostelserver.data.entity.UserEntity::class.java))
    }

    @Test
    fun `logout fails when no token provided`() {
        mockMvc.perform(
            post("/api/auth/logout")
            // No Authorization header
        )
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.message").value("No token provided"))
    }

    @Test
    fun `logout fails when token is invalid`() {
        val invalidToken = "invalid.token"
        `when`(jwtUtils.validateToken(invalidToken)).thenReturn(false)

        mockMvc.perform(
            post("/api/auth/logout")
                .header("Authorization", "Bearer $invalidToken")
        )
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.message").value("Invalid token"))
    }
}
