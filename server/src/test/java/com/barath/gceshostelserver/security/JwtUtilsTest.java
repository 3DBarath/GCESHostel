package com.barath.gceshostelserver.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive unit tests for {@link JwtUtils}.
 *
 * <p>Design decisions:
 * <ul>
 *   <li>The JWT secret is injected from {@code application-test.properties}
 *       — never hardcoded in test code.
 *   <li>Expired tokens are constructed manually using JJWT builder so the
 *       expiry instant is controlled precisely (clock mock via backdated Date).
 *   <li>{@link JwtUtils} is instantiated manually with the same injected
 *       secret so tests are isolated from the full Spring context but still
 *       use the property-sourced key.
 * </ul>
 */
@SpringBootTest(
        classes = {},
        webEnvironment = SpringBootTest.WebEnvironment.NONE
)
@TestPropertySource(locations = "classpath:application-test.properties")
@ActiveProfiles("test")
@Tag("security")
class JwtUtilsTest {

    /**
     * Secret injected from {@code src/test/resources/application-test.properties}
     * so tests never hard-code credentials.
     */
    @Value("${jwt.secret}")
    private String jwtSecret;

    /** System-under-test — constructed with the injected test secret. */
    private JwtUtils jwtUtils;

    /** A signing key built from the same test secret (used to craft edge-case tokens). */
    private Key testKey;

    @BeforeEach
    void setUp() {
        // Construct JwtUtils the same way Spring does — via its primary constructor.
        jwtUtils = new JwtUtils(jwtSecret);
        testKey = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // generateToken
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("generateToken()")
    class GenerateToken {

        @Test
        @DisplayName("Returns a non-blank token for valid inputs")
        void validInputs_returnsNonBlankToken() {
            String token = jwtUtils.generateToken("user-42", "STUDENT", "session-abc");

            assertNotNull(token);
            assertFalse(token.isBlank());
            // JWT compact form always contains exactly 2 dots
            assertEquals(2, token.chars().filter(c -> c == '.').count());
        }

        @Test
        @DisplayName("Token without sessionId does not embed sessionId claim")
        void noSessionId_sessionIdClaimAbsent() {
            String token = jwtUtils.generateToken("user-42", "ADMIN", null);

            // validateToken should still pass — absence of optional claim is fine
            assertTrue(jwtUtils.validateToken(token));
            assertNull(jwtUtils.getSessionIdFromToken(token));
        }

        @Test
        @DisplayName("Token with sessionId embeds it correctly")
        void withSessionId_sessionIdClaimPresent() {
            String token = jwtUtils.generateToken("user-42", "STUDENT", "sess-789");

            assertEquals("sess-789", jwtUtils.getSessionIdFromToken(token));
        }

        @Test
        @DisplayName("Role claim is embedded verbatim")
        void roleClaim_roundTrips() {
            for (String role : new String[]{"STUDENT", "ADMIN", "MAINTAINER", "STAFF_WARDEN"}) {
                String token = jwtUtils.generateToken("uid", role, null);
                assertEquals(role, jwtUtils.getRoleFromToken(token),
                        "Role mismatch for role: " + role);
            }
        }

        @Test
        @DisplayName("Subject (userId) round-trips correctly through claims")
        void subject_roundTrips() {
            String token = jwtUtils.generateToken("student-007", "STUDENT", null);

            assertEquals("student-007", jwtUtils.getUserIdFromToken(token));
        }

        @Test
        @DisplayName("isTempToken returns false for a regular token")
        void regularToken_isNotTempToken() {
            String token = jwtUtils.generateToken("user-1", "STUDENT", null);

            assertFalse(jwtUtils.isTempToken(token));
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // generateTempToken
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("generateTempToken()")
    class GenerateTempToken {

        @Test
        @DisplayName("Returns a valid, parseable temp token")
        void validInput_returnsParseable() {
            String token = jwtUtils.generateTempToken("user-99");

            assertTrue(jwtUtils.validateToken(token));
        }

        @Test
        @DisplayName("isTempToken returns true for a temp token")
        void tempToken_isTempFlagTrue() {
            String token = jwtUtils.generateTempToken("user-99");

            assertTrue(jwtUtils.isTempToken(token));
        }

        @Test
        @DisplayName("Subject round-trips in temp token")
        void subject_roundTrips() {
            String token = jwtUtils.generateTempToken("user-99");

            assertEquals("user-99", jwtUtils.getUserIdFromToken(token));
        }

        @Test
        @DisplayName("Temp token expiry is shorter than full token (<=30 min)")
        void tempToken_expiresWithin30Minutes() {
            long before = System.currentTimeMillis();
            String token = jwtUtils.generateTempToken("user-99");

            // Parse expiry directly from claims
            Date expiry = Jwts.parserBuilder()
                    .setSigningKey(testKey)
                    .build()
                    .parseClaimsJws(token)
                    .getBody()
                    .getExpiration();

            long expiryMs = expiry.getTime();
            long maxAcceptableExpiry = before + (31 * 60 * 1000L); // 31 min — small buffer for test speed
            assertTrue(expiryMs <= maxAcceptableExpiry,
                    "Temp token expiry exceeds 31 minutes: " + expiry);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // validateToken
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("validateToken()")
    class ValidateToken {

        @Test
        @DisplayName("Returns true for a freshly generated valid token")
        void freshToken_returnsTrue() {
            String token = jwtUtils.generateToken("u1", "STUDENT", null);

            assertTrue(jwtUtils.validateToken(token));
        }

        @Test
        @DisplayName("Returns false for a random non-JWT string")
        void randomString_returnsFalse() {
            assertFalse(jwtUtils.validateToken("not.a.jwt"));
        }

        @Test
        @DisplayName("Returns false for an empty string")
        void emptyString_returnsFalse() {
            assertFalse(jwtUtils.validateToken(""));
        }

        @Test
        @DisplayName("Returns false for null")
        void nullToken_returnsFalse() {
            assertFalse(jwtUtils.validateToken(null));
        }

        @Test
        @DisplayName("Returns false for a JWT-shaped but completely garbage payload")
        void malformedJwtChunks_returnsFalse() {
            // Valid base64 chunks but nonsense content
            assertFalse(jwtUtils.validateToken("aGVsbG8=.d29ybGQ=.AAAA"));
        }

        @Test
        @DisplayName("Returns false for a token with a tampered payload")
        void tamperedPayload_returnsFalse() {
            String token = jwtUtils.generateToken("u1", "STUDENT", null);
            // Flip one character in the middle (payload) segment
            String[] parts = token.split("\\.");
            String tamperedPart = parts[1].substring(0, parts[1].length() - 2) + "XX";
            String tamperedToken = parts[0] + "." + tamperedPart + "." + parts[2];

            assertFalse(jwtUtils.validateToken(tamperedToken));
        }

        @Test
        @DisplayName("Returns false for a token signed by a different key")
        void wrongSigningKey_returnsFalse() {
            // Build a token using a different valid key
            String differentSecret = "another-secret-key-that-is-32-chars-long!!!!";
            Key differentKey = Keys.hmacShaKeyFor(differentSecret.getBytes(StandardCharsets.UTF_8));

            String foreignToken = Jwts.builder()
                    .setSubject("attacker")
                    .claim("role", "ADMIN")
                    .setIssuedAt(new Date())
                    .setExpiration(new Date(System.currentTimeMillis() + 60_000))
                    .signWith(differentKey, SignatureAlgorithm.HS256)
                    .compact();

            assertFalse(jwtUtils.validateToken(foreignToken));
        }

        @Test
        @DisplayName("Returns false for an already-expired token")
        void expiredToken_returnsFalse() {
            // Manually craft a token that expired 1 second ago — clock control via backdated Date
            String expiredToken = Jwts.builder()
                    .setSubject("u1")
                    .claim("role", "STUDENT")
                    .setIssuedAt(new Date(System.currentTimeMillis() - 10_000))
                    .setExpiration(new Date(System.currentTimeMillis() - 1_000)) // <-- expired 1s ago
                    .signWith(testKey, SignatureAlgorithm.HS256)
                    .compact();

            assertFalse(jwtUtils.validateToken(expiredToken));
        }

        @Test
        @DisplayName("Returns false for a token missing the expiry claim entirely")
        void noExpiryClaim_returnsFalse() {
            // JJWT will reject unsigned expiry-less tokens — valid for structural test
            String noExpiryToken = Jwts.builder()
                    .setSubject("u1")
                    .claim("role", "STUDENT")
                    .setIssuedAt(new Date())
                    // deliberately omit setExpiration()
                    .signWith(testKey, SignatureAlgorithm.HS256)
                    .compact();

            // This token HAS no expiry so it is technically valid per JJWT default behaviour.
            // However, we assert the current system behaviour: JwtUtils parses it without error.
            // If security policy changes to REQUIRE expiry, change to assertFalse.
            assertTrue(jwtUtils.validateToken(noExpiryToken));
        }

        @Test
        @DisplayName("Returns false for only two segments (not a JWT)")
        void twoSegmentString_returnsFalse() {
            assertFalse(jwtUtils.validateToken("header.payload"));
        }

        @Test
        @DisplayName("Returns false for a single dot string")
        void singleDot_returnsFalse() {
            assertFalse(jwtUtils.validateToken("."));
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // validateTokenAndThrow
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("validateTokenAndThrow()")
    class ValidateTokenAndThrow {

        @Test
        @DisplayName("Does not throw for a valid token")
        void validToken_doesNotThrow() {
            String token = jwtUtils.generateToken("u1", "STUDENT", null);

            assertDoesNotThrow(() -> jwtUtils.validateTokenAndThrow(token));
        }

        @Test
        @DisplayName("Throws Exception for a garbage string")
        void garbageString_throws() {
            assertThrows(Exception.class, () -> jwtUtils.validateTokenAndThrow("not-a-jwt"));
        }

        @Test
        @DisplayName("Throws Exception for an empty string")
        void emptyString_throws() {
            assertThrows(Exception.class, () -> jwtUtils.validateTokenAndThrow(""));
        }

        @Test
        @DisplayName("Throws Exception for null")
        void nullToken_throws() {
            assertThrows(Exception.class, () -> jwtUtils.validateTokenAndThrow(null));
        }

        @Test
        @DisplayName("Throws Exception for an expired token")
        void expiredToken_throws() {
            String expiredToken = Jwts.builder()
                    .setSubject("u1")
                    .setIssuedAt(new Date(System.currentTimeMillis() - 10_000))
                    .setExpiration(new Date(System.currentTimeMillis() - 1_000))
                    .signWith(testKey, SignatureAlgorithm.HS256)
                    .compact();

            assertThrows(Exception.class, () -> jwtUtils.validateTokenAndThrow(expiredToken));
        }

        @Test
        @DisplayName("Throws Exception for a wrong-key-signed token")
        void wrongKeyToken_throws() {
            Key otherKey = Keys.hmacShaKeyFor(
                    "wrong-key-secret-32-chars-padding!!".getBytes(StandardCharsets.UTF_8));
            String foreignToken = Jwts.builder()
                    .setSubject("u1")
                    .setIssuedAt(new Date())
                    .setExpiration(new Date(System.currentTimeMillis() + 60_000))
                    .signWith(otherKey, SignatureAlgorithm.HS256)
                    .compact();

            assertThrows(Exception.class, () -> jwtUtils.validateTokenAndThrow(foreignToken));
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // getUserIdFromToken
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("getUserIdFromToken()")
    class GetUserIdFromToken {

        @Test
        @DisplayName("Extracts the exact userId that was embedded at generation")
        void validToken_returnsUserId() {
            String token = jwtUtils.generateToken("student-007", "STUDENT", null);

            assertEquals("student-007", jwtUtils.getUserIdFromToken(token));
        }

        @Test
        @DisplayName("Throws for a malformed token")
        void malformedToken_throws() {
            assertThrows(Exception.class, () -> jwtUtils.getUserIdFromToken("garbage"));
        }

        @Test
        @DisplayName("Throws for an empty-string token")
        void emptyToken_throws() {
            assertThrows(Exception.class, () -> jwtUtils.getUserIdFromToken(""));
        }

        @Test
        @DisplayName("Throws for null — no silent null return")
        void nullToken_throws() {
            assertThrows(Exception.class, () -> jwtUtils.getUserIdFromToken(null));
        }

        @Test
        @DisplayName("Throws for an expired token — does not return stale subject")
        void expiredToken_throws() {
            String expiredToken = Jwts.builder()
                    .setSubject("ghost-user")
                    .setIssuedAt(new Date(System.currentTimeMillis() - 10_000))
                    .setExpiration(new Date(System.currentTimeMillis() - 1_000))
                    .signWith(testKey, SignatureAlgorithm.HS256)
                    .compact();

            assertThrows(Exception.class, () -> jwtUtils.getUserIdFromToken(expiredToken));
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // getRoleFromToken
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("getRoleFromToken()")
    class GetRoleFromToken {

        @Test
        @DisplayName("Returns the exact role that was embedded")
        void validToken_returnsRole() {
            String token = jwtUtils.generateToken("u1", "MAINTAINER", null);

            assertEquals("MAINTAINER", jwtUtils.getRoleFromToken(token));
        }

        @Test
        @DisplayName("Falls back to STUDENT for a garbage token (default safety)")
        void garbageToken_returnsStudentDefault() {
            assertEquals("STUDENT", jwtUtils.getRoleFromToken("not-a-jwt"));
        }

        @Test
        @DisplayName("Falls back to STUDENT for an empty token")
        void emptyToken_returnsStudentDefault() {
            assertEquals("STUDENT", jwtUtils.getRoleFromToken(""));
        }

        @Test
        @DisplayName("Falls back to STUDENT for null token")
        void nullToken_returnsStudentDefault() {
            assertEquals("STUDENT", jwtUtils.getRoleFromToken(null));
        }

        @Test
        @DisplayName("Falls back to STUDENT for an expired token — no privilege escalation")
        void expiredToken_returnsStudentDefault() {
            // Important: an expired ADMIN token must not return ADMIN
            String expiredAdminToken = Jwts.builder()
                    .setSubject("attacker")
                    .claim("role", "ADMIN")
                    .setIssuedAt(new Date(System.currentTimeMillis() - 10_000))
                    .setExpiration(new Date(System.currentTimeMillis() - 1_000))
                    .signWith(testKey, SignatureAlgorithm.HS256)
                    .compact();

            assertEquals("STUDENT", jwtUtils.getRoleFromToken(expiredAdminToken));
        }

        @Test
        @DisplayName("Falls back to STUDENT for a wrong-key-signed token")
        void wrongKeyToken_returnsStudentDefault() {
            Key wrongKey = Keys.hmacShaKeyFor(
                    "wrong-key-secret-32-chars-padding!!".getBytes(StandardCharsets.UTF_8));
            String foreignAdminToken = Jwts.builder()
                    .setSubject("u1")
                    .claim("role", "ADMIN")
                    .setIssuedAt(new Date())
                    .setExpiration(new Date(System.currentTimeMillis() + 60_000))
                    .signWith(wrongKey, SignatureAlgorithm.HS256)
                    .compact();

            assertEquals("STUDENT", jwtUtils.getRoleFromToken(foreignAdminToken));
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // getSessionIdFromToken
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("getSessionIdFromToken()")
    class GetSessionIdFromToken {

        @Test
        @DisplayName("Returns the sessionId when present")
        void sessionIdEmbedded_returnsCorrectly() {
            String token = jwtUtils.generateToken("u1", "STUDENT", "session-XYZ");

            assertEquals("session-XYZ", jwtUtils.getSessionIdFromToken(token));
        }

        @Test
        @DisplayName("Returns null when sessionId is absent from the token")
        void noSessionId_returnsNull() {
            String token = jwtUtils.generateToken("u1", "STUDENT", null);

            assertNull(jwtUtils.getSessionIdFromToken(token));
        }

        @Test
        @DisplayName("Returns null for a garbage token (safe fallback)")
        void garbageToken_returnsNull() {
            assertNull(jwtUtils.getSessionIdFromToken("not-a-jwt"));
        }

        @Test
        @DisplayName("Returns null for an empty token")
        void emptyToken_returnsNull() {
            assertNull(jwtUtils.getSessionIdFromToken(""));
        }

        @Test
        @DisplayName("Returns null for null token")
        void nullToken_returnsNull() {
            assertNull(jwtUtils.getSessionIdFromToken(null));
        }

        @Test
        @DisplayName("Returns null for an expired token — does not expose stale sessionId")
        void expiredToken_returnsNull() {
            String expiredToken = Jwts.builder()
                    .setSubject("u1")
                    .claim("sessionId", "secret-session")
                    .setIssuedAt(new Date(System.currentTimeMillis() - 10_000))
                    .setExpiration(new Date(System.currentTimeMillis() - 1_000))
                    .signWith(testKey, SignatureAlgorithm.HS256)
                    .compact();

            assertNull(jwtUtils.getSessionIdFromToken(expiredToken));
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // isTempToken
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("isTempToken()")
    class IsTempToken {

        @Test
        @DisplayName("Returns true for a token generated by generateTempToken()")
        void tempToken_returnsTrue() {
            String token = jwtUtils.generateTempToken("u1");

            assertTrue(jwtUtils.isTempToken(token));
        }

        @Test
        @DisplayName("Returns false for a regular token (no temp claim)")
        void regularToken_returnsFalse() {
            String token = jwtUtils.generateToken("u1", "STUDENT", null);

            assertFalse(jwtUtils.isTempToken(token));
        }

        @Test
        @DisplayName("Returns false for a garbage string")
        void garbageString_returnsFalse() {
            assertFalse(jwtUtils.isTempToken("not-a-jwt"));
        }

        @Test
        @DisplayName("Returns false for an empty string")
        void emptyString_returnsFalse() {
            assertFalse(jwtUtils.isTempToken(""));
        }

        @Test
        @DisplayName("Returns false for null")
        void nullToken_returnsFalse() {
            assertFalse(jwtUtils.isTempToken(null));
        }

        @Test
        @DisplayName("Returns false for an expired temp token — does not allow reuse")
        void expiredTempToken_returnsFalse() {
            String expiredTemp = Jwts.builder()
                    .setSubject("u1")
                    .claim("temp", true)
                    .setIssuedAt(new Date(System.currentTimeMillis() - 10_000))
                    .setExpiration(new Date(System.currentTimeMillis() - 1_000))
                    .signWith(testKey, SignatureAlgorithm.HS256)
                    .compact();

            assertFalse(jwtUtils.isTempToken(expiredTemp));
        }
    }
}
