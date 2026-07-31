package com.barath.gceshostelserver.service

import com.barath.common.dto.OnboardingRequest
import com.barath.common.dto.OnboardingResponse
import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.data.entity.SessionEntity
import com.barath.gceshostelserver.data.mapper.toDomain
import com.barath.gceshostelserver.entity.RefreshTokenEntity
import com.barath.gceshostelserver.repository.RefreshTokenRepository
import com.barath.gceshostelserver.repository.SessionRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.getStudentOrThrow
import com.barath.gceshostelserver.security.JwtUtils
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime
import java.util.UUID

@Service
class OnboardingService(
    private val userRepository: UserRepository,
    private val sessionRepository: SessionRepository,
    private val refreshTokenRepository: RefreshTokenRepository,
    private val passwordEncoder: PasswordEncoder,
    private val jwtUtils: JwtUtils
) {

    @Transactional
    fun completeOnboarding(tempToken: String, request: OnboardingRequest): OnboardingResponse {

        if (!jwtUtils.validateToken(tempToken) || !jwtUtils.isTempToken(tempToken)) {
            throw PermissionDeniedException("Invalid or expired onboarding token")
        }

        val userId = jwtUtils.getUserIdFromToken(tempToken)
        val student = userRepository.getStudentOrThrow(userId)

        if (student.isProfileComplete) {
            throw ValidationException("Profile already complete")
        }

        if (request.newPassword != request.confirmPassword) {
            throw ValidationException("Passwords do not match")
        }

        if (request.newPassword.length < 6) {
            throw ValidationException("Password must be at least 6 characters")
        }

        val normalizedGender = request.gender.uppercase()
        if (normalizedGender !in listOf("MALE", "FEMALE")) {
            throw ValidationException("Invalid gender. Must be MALE or FEMALE")
        }

        if (request.name.isBlank()) {
            throw ValidationException("Name cannot be empty")
        }

        if (request.email.isBlank()) {
            throw ValidationException("Email cannot be empty")
        }

        val emailRegex = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,6}$".toRegex()
        if (!emailRegex.matches(request.email)) {
            throw ValidationException("Invalid email format")
        }

        val existingUserWithEmail = userRepository.findByEmail(request.email).orElse(null)
        if (existingUserWithEmail != null && existingUserWithEmail.id != student.id) {
            throw ValidationException("Email already in use")
        }

        student.name = request.name
        student.gender = normalizedGender
        student.email = request.email
        student.password = passwordEncoder.encode(request.newPassword)
        student.isProfileComplete = true
        userRepository.save(student)

        val newSession = SessionEntity(
            userId = student.id,
            deviceId = "onboarding_device",
            accessToken = "",
            isActive = true
        )
        val savedSession = sessionRepository.save(newSession)

        val accessToken = jwtUtils.generateToken(
            userId = student.id,
            role = student.admin_level,
            sessionId = savedSession.sessionId
        )

        savedSession.accessToken = accessToken
        sessionRepository.save(savedSession)

        val refreshToken = UUID.randomUUID().toString()
        val refreshTokenEntity = RefreshTokenEntity(
            token = refreshToken,
            userId = student.id,
            expiresAt = LocalDateTime.now().plusDays(365)
        )
        refreshTokenRepository.save(refreshTokenEntity)

        return OnboardingResponse(
            success = true,
            message = "Onboarding completed successfully",
            user = student.toDomain(),
            token = accessToken,
            refreshToken = refreshToken
        )
    }
}
