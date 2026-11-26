package com.barath.gceshostelserver.service

import com.github.benmanes.caffeine.cache.Caffeine
import org.springframework.stereotype.Service
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.TimeUnit

/**
 * Issues and consumes short-lived, single-use SSO tickets so browsers and
 * WebViews do not need to pass long-lived Bearer JWTs in URL query strings.
 */
@Service
class SsoTicketService {

    private val secureRandom = SecureRandom()
    private val encoder = Base64.getUrlEncoder().withoutPadding()

    private val tickets = Caffeine.newBuilder()
        .maximumSize(2000)
        .expireAfterWrite(60, TimeUnit.SECONDS)
        .build<String, String>()

    fun issueTicket(userId: String): String {
        val bytes = ByteArray(32)
        secureRandom.nextBytes(bytes)
        val ticket = encoder.encodeToString(bytes)
        tickets.put(ticket, userId)
        return ticket
    }

    /** Atomically consumes a one-time ticket and returns the associated userId, or null if invalid/expired. */
    fun consumeTicket(ticket: String?): String? {
        if (ticket.isNullOrBlank()) return null
        return tickets.asMap().remove(ticket.trim())
    }
}
