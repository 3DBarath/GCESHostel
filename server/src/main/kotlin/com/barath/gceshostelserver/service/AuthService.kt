package com.barath.gceshostelserver.service

import com.barath.gceshostelserver.repository.UserRepository
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime
import java.util.*

@Service
class AuthService @Autowired constructor(
    private val userRepository: UserRepository,
    private val emailService: EmailService,
    private val passwordEncoder: PasswordEncoder,
    private val appStatsRepository: com.barath.gceshostelserver.repository.DailySystemStatsRepository
) {

    private val MAX_DAILY_EMAILS = 300

    @Transactional
    fun forgotPassword(email: String, platform: String = "WEB") {
        // 1. Check Rate Limit
        val today = java.time.LocalDate.now()
        val stats = appStatsRepository.findById(today).orElse(
            com.barath.gceshostelserver.entity.DailySystemStats(date = today, emailCount = 0)
        )

        if (stats.emailCount >= MAX_DAILY_EMAILS) {
            throw RuntimeException("Daily email limit reached. Please try again tomorrow.")
        }

        val user = userRepository.findByEmail(email).orElseThrow {
            RuntimeException("User not found with email: $email")
        }

        val token = UUID.randomUUID().toString()
        user.resetPasswordToken = token
        user.resetPasswordTokenExpiry = LocalDateTime.now().plusMinutes(30) // Token valid for 30 minutes
        userRepository.save(user)

        // Increment stats
        stats.emailCount += 1
        appStatsRepository.save(stats)

        val resetLink = "https://gceshostel.com/reset-password?token=$token"
        
        val emailBody = if (platform.uppercase() == "APP") {
            """
            <html>
            <body style="font-family: Arial, sans-serif; line-height: 1.6; color: #333;">
                <div style="max-width: 600px; margin: 0 auto; padding: 20px; border: 1px solid #e0e0e0; border-radius: 8px;">
                    <h2 style="color: #2c3e50; text-align: center;">Reset Your Password</h2>
                    <p>Hello,</p>
                    <p>You requested a password reset for the <strong>GCES Hostel App</strong>.</p>
                    <p>Copy the token below and paste it into the app to reset your password:</p>
                    
                    <div style="background-color: #f8f9fa; padding: 15px; border-radius: 6px; text-align: center; margin: 20px 0;">
                        <span style="font-family: monospace; font-size: 24px; font-weight: bold; letter-spacing: 2px; color: #007bff;">$token</span>
                    </div>
                    
                    <p>This token is valid for <strong>30 minutes</strong>.</p>
                    <p style="font-size: 12px; color: #777; margin-top: 30px; text-align: center;">If you did not request this, please ignore this email.</p>
                </div>
            </body>
            </html>
            """.trimIndent()
        } else {
             """
            <html>
            <body style="font-family: Arial, sans-serif; line-height: 1.6; color: #333;">
                <div style="max-width: 600px; margin: 0 auto; padding: 20px; border: 1px solid #e0e0e0; border-radius: 8px;">
                    <h2 style="color: #2c3e50; text-align: center;">Reset Your Password</h2>
                    <p>Hello,</p>
                    <p>You requested a password reset for the <strong>GCES Hostel Staff Portal</strong>.</p>
                    <p>Click the button below to reset your password:</p>
                    
                    <div style="text-align: center; margin: 30px 0;">
                        <a href="$resetLink" style="background-color: #007bff; color: white; padding: 12px 24px; text-decoration: none; border-radius: 4px; font-weight: bold;">Reset Password</a>
                    </div>
                    
                    <p>Or verify using this link: <a href="$resetLink">$resetLink</a></p>
                    
                    <p>This link is valid for <strong>30 minutes</strong>.</p>
                    <p style="font-size: 12px; color: #777; margin-top: 30px; text-align: center;">If you did not request this, please ignore this email.</p>
                </div>
            </body>
            </html>
            """.trimIndent()
        }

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
