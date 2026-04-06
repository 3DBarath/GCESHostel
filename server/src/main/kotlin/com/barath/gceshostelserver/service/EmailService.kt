package com.barath.gceshostelserver.service

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.mail.javamail.JavaMailSender
import org.springframework.mail.javamail.MimeMessageHelper
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Service

@Service
class EmailService {

    @Autowired
    private lateinit var mailSender: JavaMailSender

    @Value("\${app.email.sender}")
    private lateinit var senderEmail: String

    private val logger = LoggerFactory.getLogger(EmailService::class.java)

    @Async
    fun sendEmail(to: String, subject: String, body: String) {
        try {
            val message = mailSender.createMimeMessage()
            val helper = MimeMessageHelper(message, true, "UTF-8")
            helper.setFrom(senderEmail)
            helper.setTo(to)
            helper.setSubject(subject)
            helper.setText(body, true)
            mailSender.send(message)
            logger.info("Email sent successfully to $to")
        } catch (e: Exception) {
            logger.error("Failed to send email to $to", e)
            throw RuntimeException("Failed to send email")
        }
    }
}
