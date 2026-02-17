package com.barath.gceshostelserver.service

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.mail.SimpleMailMessage
import org.springframework.mail.javamail.JavaMailSender
import org.springframework.stereotype.Service

@Service
class EmailService {

    @Autowired
    private lateinit var mailSender: JavaMailSender

    @Value("\${spring.mail.username}")
    private lateinit var senderEmail: String

    private val logger = LoggerFactory.getLogger(EmailService::class.java)

    fun sendEmail(to: String, subject: String, body: String) {
        try {
            val message = SimpleMailMessage()
            message.from = senderEmail
            message.setTo(to)
            message.subject = subject
            message.text = body
            mailSender.send(message)
            logger.info("Email sent successfully to $to")
        } catch (e: Exception) {
            logger.error("Failed to send email to $to", e)
            throw RuntimeException("Failed to send email")
        }
    }
}
