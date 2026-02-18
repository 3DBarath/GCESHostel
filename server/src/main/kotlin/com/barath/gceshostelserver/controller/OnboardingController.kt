package com.barath.gceshostelserver.controller

import com.barath.common.dto.OnboardingRequest
import com.barath.common.dto.OnboardingResponse
import com.barath.gceshostelserver.data.entity.SessionEntity
import com.barath.gceshostelserver.data.mapper.toDomain
import com.barath.gceshostelserver.repository.SessionRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.repository.getStudentOrThrow
import com.barath.gceshostelserver.security.JwtUtils
import org.springframework.http.ResponseEntity
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/auth/onboarding")
class OnboardingController(
    private val userRepository: UserRepository,
    private val sessionRepository: SessionRepository,
    private val passwordEncoder: PasswordEncoder,
    private val jwtUtils: JwtUtils
) {

    @PostMapping("/complete")
    @Transactional
    fun completeOnboarding(
        @RequestHeader("Authorization") authHeader: String,
        @RequestBody request: OnboardingRequest
    ): ResponseEntity<OnboardingResponse> {


        val token = authHeader.replace("Bearer ", "")

        if (!jwtUtils.validateToken(token) || !jwtUtils.isTempToken(token)) {
            return ResponseEntity.status(401).body(
                OnboardingResponse(message = "Invalid or expired onboarding token")
            )
        }

        val userId = jwtUtils.getUserIdFromToken(token)
        val student = userRepository.getStudentOrThrow(userId)

        if (student.isProfileComplete) {
            return ResponseEntity.badRequest().body(
                OnboardingResponse(message = "Profile already complete")
            )
        }

        if (request.newPassword != request.confirmPassword) {
            return ResponseEntity.badRequest().body(
                OnboardingResponse(message = "Passwords do not match")
            )
        }

        if (request.newPassword.length < 6) {
            return ResponseEntity.badRequest().body(
                OnboardingResponse(message = "Password must be at least 6 characters")
            )
        }

        if (request.gender !in listOf("MALE", "FEMALE", "Male", "Female")) {
            return ResponseEntity.badRequest().body(
                OnboardingResponse(message = "Invalid gender. Must be MALE or FEMALE")
            )
        }

        if (request.name.isBlank()) {
            return ResponseEntity.badRequest().body(
                OnboardingResponse(message = "Name cannot be empty")
            )
        }

        if (request.email.isBlank()) {
            return ResponseEntity.badRequest().body(
                OnboardingResponse(message = "Email cannot be empty")
            )
        }
        
        // Simple email regex check
        val emailRegex = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,6}$".toRegex()
        if (!emailRegex.matches(request.email)) {
             return ResponseEntity.badRequest().body(
                OnboardingResponse(message = "Invalid email format")
            )
        }

        val existingUserWithEmail = userRepository.findByEmail(request.email).orElse(null)
        if (existingUserWithEmail != null && existingUserWithEmail.id != student.id) {
            return ResponseEntity.badRequest().body(
                OnboardingResponse(message = "Email already in use")
            )
        }

        student.name = request.name
        student.gender = request.gender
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

        return ResponseEntity.ok(
            OnboardingResponse(
                success = true,
                message = "Onboarding completed successfully",
                user = student.toDomain(),
                token = accessToken
            )
        )
    }
}
