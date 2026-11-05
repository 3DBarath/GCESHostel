package com.barath.gceshostelserver.service

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

class NoDuePortalSSOServiceTest {

    private val testSecret = "test-hostel-sso-secret-0123456789abcdef"
    private val service = NoDuePortalSSOService(
        portalUrl = "https://nodue.gces.net.in/",
        ssoSecret = testSecret
    )

    @Test
    @DisplayName("Signer produces the reference test-vector signature")
    fun signerMatchesTestVector() {
        val sig = NoDuePortalSSOService.sign(
            secret = testSecret,
            ts = "1700000000",
            nonce = "abcdefghijklmnopqrstuvwx",
            user = "warden01"
        )

        assertEquals("65c0e08c301d10c0eea23b62e294a6e99ec0a849848d84d516c346dea40a091b", sig)
    }

    @Test
    @DisplayName("buildHostelSsoParams returns the signed values it sends")
    fun buildParamsReturnsSignedValues() {
        val params = service.buildHostelSsoParams(
            username = "warden01",
            ts = "1700000000",
            nonce = "abcdefghijklmnopqrstuvwx"
        )

        assertEquals("1700000000", params.ts)
        assertEquals("abcdefghijklmnopqrstuvwx", params.nonce)
        assertEquals("warden01", params.user)
        assertEquals("65c0e08c301d10c0eea23b62e294a6e99ec0a849848d84d516c346dea40a091b", params.sig)
    }

    @Test
    @DisplayName("Empty username signs an empty last line")
    fun emptyUsernameSignsEmptyLastLine() {
        val params = service.buildHostelSsoParams(
            username = "",
            ts = "1700000000",
            nonce = "abcdefghijklmnopqrstuvwx"
        )

        assertEquals("", params.user)
        assertEquals(
            NoDuePortalSSOService.sign(testSecret, "1700000000", "abcdefghijklmnopqrstuvwx", ""),
            params.sig
        )
    }

    @Test
    @DisplayName("Unsafe characters in the username are replaced")
    fun unsafeUsernameCharactersAreReplaced() {
        val params = service.buildHostelSsoParams(
            username = "warden 01/../../etc",
            ts = "1700000000",
            nonce = "abcdefghijklmnopqrstuvwx"
        )

        assertEquals("warden_01_.._.._etc", params.user)
        assertEquals(
            NoDuePortalSSOService.sign(testSecret, "1700000000", "abcdefghijklmnopqrstuvwx", params.user),
            params.sig
        )
    }

    @Test
    @DisplayName("Generated nonce is fresh and uses only the approved alphabet")
    fun generatedNonceIsFreshAndAllowed() {
        val first = service.buildHostelSsoParams("warden01")
        val second = service.buildHostelSsoParams("warden01")

        assertTrue(first.nonce.matches(Regex("[A-Za-z0-9_-]{16,128}")))
        assertTrue(second.nonce.matches(Regex("[A-Za-z0-9_-]{16,128}")))
        assertNotEquals(first.nonce, second.nonce)
        assertNotEquals(first.sig, second.sig)
    }

    @Test
    @DisplayName("Portal URL trailing slash is removed")
    fun portalUrlTrailingSlashIsRemoved() {
        assertEquals("https://nodue.gces.net.in", service.portalUrl)
    }

    @Test
    @DisplayName("Missing secret means the service is not configured")
    fun missingSecretIsNotConfigured() {
        val unconfigured = NoDuePortalSSOService("https://nodue.gces.net.in", "")

        assertFalse(unconfigured.isConfigured)
        assertThrows(IllegalStateException::class.java) {
            unconfigured.buildHostelSsoParams("warden01")
        }
    }
}
