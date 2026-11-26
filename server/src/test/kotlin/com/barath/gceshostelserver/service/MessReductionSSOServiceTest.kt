package com.barath.gceshostelserver.service

import com.fasterxml.jackson.databind.ObjectMapper
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

class MessReductionSSOServiceTest {

    private val testSecret = "test-messreduction-sso-secret-0123456789"
    private val service = MessReductionSSOService(
        objectMapper = ObjectMapper(),
        messReductionUrl = "https://messreduction.gces.net.in/",
        defaultUsername = "office",
        defaultPassword = "REDACTED_STAFF_PASSWORD",
        defaultRole = "Office",
        ssoSecret = testSecret
    )

    @Test
    @DisplayName("buildStudentSsoParams returns deterministic HMAC-SHA256 signature for fixed ts and nonce")
    fun buildStudentSsoParams_returnsDeterministicSignature() {
        val params = service.buildStudentSsoParams(
            regno = "22CS001",
            ts = "1700000000",
            nonce = "abcdefghijklmnopqrstuvwx"
        )

        assertEquals("1700000000", params.ts)
        assertEquals("abcdefghijklmnopqrstuvwx", params.nonce)
        assertEquals("22CS001", params.regno)
        assertEquals(
            MessReductionSSOService.sign(testSecret, "1700000000", "abcdefghijklmnopqrstuvwx", "22CS001"),
            params.sig
        )
        assertTrue(params.sig.matches(Regex("[0-9a-f]{64}")))
    }

    @Test
    @DisplayName("Unsafe characters in regno are sanitized before signing")
    fun unsafeRegnoCharactersAreSanitized() {
        val params = service.buildStudentSsoParams(
            regno = " 22CS 001/../../etc ",
            ts = "1700000000",
            nonce = "abcdefghijklmnopqrstuvwx"
        )

        assertEquals("22CS_001_.._.._etc", params.regno)
        assertEquals(
            MessReductionSSOService.sign(testSecret, "1700000000", "abcdefghijklmnopqrstuvwx", params.regno),
            params.sig
        )
    }

    @Test
    @DisplayName("Blank regno throws IllegalArgumentException")
    fun blankRegnoThrows() {
        assertThrows(IllegalArgumentException::class.java) {
            service.buildStudentSsoParams("   ")
        }
    }

    @Test
    @DisplayName("Generated nonce is fresh and URL-safe base64")
    fun generatedNonceIsFreshAndAllowed() {
        val first = service.buildStudentSsoParams("22CS001")
        val second = service.buildStudentSsoParams("22CS001")

        assertTrue(first.nonce.matches(Regex("[A-Za-z0-9_-]{16,128}")))
        assertTrue(second.nonce.matches(Regex("[A-Za-z0-9_-]{16,128}")))
        assertNotEquals(first.nonce, second.nonce)
        assertNotEquals(first.sig, second.sig)
    }

    @Test
    @DisplayName("messReductionUrl trailing slash is removed")
    fun trailingSlashIsRemoved() {
        assertEquals("https://messreduction.gces.net.in", service.messReductionUrl)
    }

    @Test
    @DisplayName("Missing SSO secret marks student SSO as unconfigured")
    fun missingSecretIsNotConfigured() {
        val unconfigured = MessReductionSSOService(
            objectMapper = ObjectMapper(),
            messReductionUrl = "https://messreduction.gces.net.in",
            defaultUsername = "office",
            defaultPassword = "REDACTED_STAFF_PASSWORD",
            defaultRole = "Office",
            ssoSecret = ""
        )

        assertFalse(unconfigured.isStudentSsoConfigured)
        assertThrows(IllegalStateException::class.java) {
            unconfigured.buildStudentSsoParams("22CS001")
        }
    }
}
