package com.barath.gceshostelserver.service

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Known-answer vectors for the GCESHostel -> app staff handoff (SSO v2).
 * The same vectors are asserted by the verifiers:
 *   Outpass         backend/tests/hostelSso.test.js
 *   MessReduction   HostelSsoServiceTest#appSignature_knownAnswer
 */
class AppSsoSignerTest {

    private val secret = "0123456789abcdef0123456789abcdef"

    @Test
    fun `outpass vector matches verifier`() {
        assertEquals(
            "bcc8494208466bb39db2c4dce84adc78de88fdcc5d21002ee930bc0154168d97",
            AppSsoSigner.sign(secret, "OUTPASS", "1700000000", "nonce-1", "STF012")
        )
    }

    @Test
    fun `mess reduction vector matches verifier`() {
        assertEquals(
            "69b3fd5ed417ea680db905ce17e657c19d55b5b889519732bfb59f3d0edac038",
            AppSsoSigner.sign(secret, "MESS_REDUCTION", "1700000000", "nonce-1", "STF012")
        )
    }

    @Test
    fun `build produces fresh nonce and verifiable signature`() {
        val a = AppSsoSigner.build(secret, "OUTPASS", "STF012")
        val b = AppSsoSigner.build(secret, "OUTPASS", "STF012")
        assertNotEquals(a.nonce, b.nonce)
        assertEquals("STF012", a.uid)
        assertEquals(AppSsoSigner.sign(secret, "OUTPASS", a.ts, a.nonce, a.uid), a.sig)
        assertTrue(kotlin.math.abs(a.ts.toLong() - System.currentTimeMillis() / 1000) <= 5)
    }
}
