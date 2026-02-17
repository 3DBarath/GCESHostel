package com.barath.gceshostelserver.service

import com.barath.gceshostelserver.repository.UserRepository
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime
import java.util.*

@Service
class AuthService(
    private val userRepository: UserRepository,
    private val emailService: EmailService,
    private val passwordEncoder: PasswordEncoder
) {

    @Transactional
    fun forgotPassword(email: String) {
        val user = userRepository.findByEmail(email).orElseThrow {
            RuntimeException("User not found with email: $email")
        }

        val token = UUID.randomUUID().toString()
        user.resetPasswordToken = token
        user.resetPasswordTokenExpiry = LocalDateTime.now().plusMinutes(30) // Token valid for 30 minutes
        userRepository.save(user)

        val resetLink = "https://gceshostel.com/reset-password?token=$token" // Replace with actual frontend URL
        val emailBody = "Click the link to reset your password: $resetLink"

        emailService.sendEmail(email, "Password Reset Request", emailBody)
    }

    @Transactional
    fun resetPassword(token: String, newPassword: String) {
        val user = userRepository.findByResetPasswordToken(token).orElseThrow {
            RuntimeException("Invalid password reset token")
        }

        if (user.resetPasswordTokenExpiry!!.isBefore(LocalDateTime.now())) {
            throw RuntimeException("Password reset token has expired")
        }

        user.password = passwordEncoder.encode(newPassword)
        user.resetPasswordToken = null
        user.resetPasswordTokenExpiry = null
        userRepository.save(user)
    }
}
