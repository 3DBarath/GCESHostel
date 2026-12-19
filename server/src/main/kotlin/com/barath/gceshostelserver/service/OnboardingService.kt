package com.barath.gceshostelserver.service

import com.barath.common.dto.OnboardingForm
import com.barath.common.dto.OnboardingRequest
import com.barath.common.dto.OnboardingResponse
import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.data.entity.SessionEntity
import com.barath.gceshostelserver.data.entity.StaffEntity
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.data.mapper.toDomain
import com.barath.gceshostelserver.entity.RefreshTokenEntity
import com.barath.gceshostelserver.repository.RefreshTokenRepository
import com.barath.gceshostelserver.repository.SessionRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.getOrThrow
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

    /** The account behind a temporary sign-in token that still has to complete first-time setup. */
    private fun pendingUser(tempToken: String): com.barath.gceshostelserver.data.entity.UserEntity {
        if (!jwtUtils.validateToken(tempToken) || !jwtUtils.isTempToken(tempToken)) {
            throw PermissionDeniedException("Invalid or expired onboarding token")
        }
        val user = userRepository.getOrThrow(jwtUtils.getUserIdFromToken(tempToken), "User")
        if (user.isProfileComplete) {
            throw ValidationException("Profile already complete")
        }
        return user
    }

    @Transactional(readOnly = true)
    fun form(tempToken: String): OnboardingForm {
        val user = pendingUser(tempToken)
        return when (user) {
            is StaffEntity -> OnboardingForm("STAFF", askGender = false, email = user.email, phoneNumber = user.phoneNumber)
            is StudentEntity -> OnboardingForm("STUDENT", askGender = true, email = user.email, phoneNumber = user.phoneNumber)
            else -> OnboardingForm("STUDENT", askGender = true)
        }
    }

    @Transactional
    fun completeOnboarding(tempToken: String, request: OnboardingRequest): OnboardingResponse {
        val user = pendingUser(tempToken)

        if (request.newPassword != request.confirmPassword) {
            throw ValidationException("Passwords do not match")
        }

        if (request.newPassword.length < 6) {
            throw ValidationException("Password must be at least 6 characters")
        }

        if (user is StudentEntity) {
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
            if (existingUserWithEmail != null && existingUserWithEmail.id != user.id) {
                throw ValidationException("Email already in use")
            }

            // The hostel office and staff reach students on this number, so it is required.
            if (request.phoneNumber.isNullOrBlank()) {
                throw ValidationException("Enter your mobile number")
            }
            val phone = StudentContactService.normalize(request.phoneNumber)

            user.name = request.name
            user.gender = normalizedGender
            user.email = request.email
            user.phoneNumber = phone
        } else if (user is StaffEntity) {
            // Staff give their own name, email, mobile number and password here. The hostel
            // office sets their ID, role, gender and responsibilities when it adds them, so the
            // gender sent here is ignored.
            if (request.name.isBlank()) {
                throw ValidationException("Name cannot be empty")
            }
            val email = request.email.trim().lowercase()
            val emailRegex = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,6}$".toRegex()
            if (!emailRegex.matches(email)) {
                throw ValidationException("Invalid email format")
            }
            val existingUserWithEmail = userRepository.findByEmail(email).orElse(null)
            if (existingUserWithEmail != null && existingUserWithEmail.id != user.id) {
                throw ValidationException("Email already in use")
            }
            if (request.phoneNumber.isNullOrBlank()) {
                throw ValidationException("Enter your mobile number")
            }
            user.name = request.name.trim()
            user.email = email
            user.phoneNumber = StudentContactService.normalize(request.phoneNumber)
        }

        user.password = passwordEncoder.encode(request.newPassword)
        user.isProfileComplete = true
        userRepository.save(user)

        val newSession = SessionEntity(
            userId = user.id,
            deviceId = "onboarding_device",
            accessToken = "",
            isActive = true
        )
        val savedSession = sessionRepository.save(newSession)

        val accessToken = jwtUtils.generateToken(
            userId = user.id,
            role = user.role ?: "STUDENT",
            sessionId = savedSession.sessionId
        )

        savedSession.accessToken = accessToken
        sessionRepository.save(savedSession)

        val refreshToken = UUID.randomUUID().toString()
        val refreshTokenEntity = RefreshTokenEntity(
            token = refreshToken,
            userId = user.id,
            expiresAt = LocalDateTime.now().plusDays(365)
        )
        refreshTokenRepository.save(refreshTokenEntity)

        return OnboardingResponse(
            success = true,
            message = "Onboarding completed successfully",
            user = user.toDomain(),
            token = accessToken,
            refreshToken = refreshToken
        )
    }
}
