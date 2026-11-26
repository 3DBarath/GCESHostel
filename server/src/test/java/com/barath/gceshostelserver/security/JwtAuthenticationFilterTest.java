package com.barath.gceshostelserver.security;

import com.barath.gceshostelserver.data.entity.SessionEntity;
import com.barath.gceshostelserver.repository.SessionRepository;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.MalformedJwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.aot.DisabledInAotMode;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Comprehensive tests for {@link JwtAuthenticationFilter}.
 *
 * <p>Design decisions:
 * <ul>
 *   <li>{@link JwtUtils} is a {@link MockitoBean} — this lets us precisely control every
 *       JWT outcome (valid, expired, wrong-key, etc.) without crafting real tokens
 *       in filter tests. Real token tests belong in {@code JwtUtilsTest}.
 *   <li>{@link FilterChain} is always a Mockito mock — we verify whether
 *       {@code doFilter()} was invoked (pass-through) or not (short-circuit with 401).
 *   <li>{@link SecurityContextHolder} is cleared before each test to prevent bleed
 *       between test cases — this is the most common filter test bug.
 *   <li>Response body assertions parse JSON structure (contains key/value)
 *       rather than asserting exact byte length, making tests robust to whitespace changes.
 *   <li>Skipped-path early-exit tests verify nothing in the JWT pipeline is touched.
 * </ul>
 */
@ContextConfiguration(classes = {JwtAuthenticationFilter.class})
@TestPropertySource(locations = "classpath:application-test.properties")
@DisabledInAotMode
@ExtendWith(SpringExtension.class)
@Tag("security")
class JwtAuthenticationFilterTest {

    @Autowired
    private JwtAuthenticationFilter filter;

    @MockitoBean
    private JwtUtils jwtUtils;

    @MockitoBean
    private SessionRepository sessionRepository;

    @MockitoBean
    private com.barath.gceshostelserver.repository.UserRepository userRepository;

    /** Cleared before each test to avoid SecurityContext and cache bleed between cases. */
    @BeforeEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
        if (filter != null) {
            filter.clearAuthCaches();
        }
    }

    @AfterEach
    void resetSecurityContext() {
        SecurityContextHolder.clearContext();
        if (filter != null) {
            filter.clearAuthCaches();
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Skipped paths (no JWT processing at all)
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Skipped paths — filter must pass-through without JWT processing")
    class SkippedPaths {

        @Test
        @DisplayName("/api/auth/refresh — passes through, no JWT methods called")
        void refreshPath_passesThroughNoJwtCalls() throws Exception {
            MockHttpServletRequest request = requestFor("/api/auth/refresh");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            filter.doFilterInternal(request, response, chain);

            verify(chain).doFilter(request, response);
            verifyNoInteractions(jwtUtils);
            assertNull(SecurityContextHolder.getContext().getAuthentication());
        }

        @Test
        @DisplayName("/api/login — passes through, no JWT methods called")
        void loginPath_passesThroughNoJwtCalls() throws Exception {
            MockHttpServletRequest request = requestFor("/api/login");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            filter.doFilterInternal(request, response, chain);

            verify(chain).doFilter(request, response);
            verifyNoInteractions(jwtUtils);
        }

        @Test
        @DisplayName("/api/register — passes through, no JWT methods called")
        void registerPath_passesThroughNoJwtCalls() throws Exception {
            MockHttpServletRequest request = requestFor("/api/register");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            filter.doFilterInternal(request, response, chain);

            verify(chain).doFilter(request, response);
            verifyNoInteractions(jwtUtils);
        }

        @Test
        @DisplayName("Nested sub-path of /api/login (e.g. /api/login/otp) also skipped")
        void loginSubPath_passesThroughNoJwtCalls() throws Exception {
            MockHttpServletRequest request = requestFor("/api/login/otp");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            filter.doFilterInternal(request, response, chain);

            verify(chain).doFilter(request, response);
            verifyNoInteractions(jwtUtils);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Missing / Malformed Authorization header
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Missing or malformed Authorization header")
    class MissingOrMalformedHeader {

        @Test
        @DisplayName("No Authorization header — passes through, SecurityContext empty")
        void noAuthHeader_passesThroughWithEmptyContext() throws Exception {
            MockHttpServletRequest request = requestFor("/api/secure/whatever");
            // No Authorization header added
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            filter.doFilterInternal(request, response, chain);

            verify(chain).doFilter(request, response);
            verifyNoInteractions(jwtUtils);
            assertNull(SecurityContextHolder.getContext().getAuthentication());
        }

        @Test
        @DisplayName("Authorization header without 'Bearer ' prefix — passes through, no JWT validation")
        void basicAuthHeader_passesThroughWithoutJwtValidation() throws Exception {
            MockHttpServletRequest request = requestFor("/api/secure/data");
            request.addHeader("Authorization", "Basic dXNlcjpwYXNz");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            filter.doFilterInternal(request, response, chain);

            verify(chain).doFilter(request, response);
            verifyNoInteractions(jwtUtils);
        }

        @Test
        @DisplayName("'Bearer' without space or token — passes through")
        void bearerWithoutToken_passesThroughWithoutJwtValidation() throws Exception {
            MockHttpServletRequest request = requestFor("/api/secure/data");
            request.addHeader("Authorization", "Bearer");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            filter.doFilterInternal(request, response, chain);

            // "Bearer" does not start with "Bearer " (with space), so parseJwt returns null
            verify(chain).doFilter(request, response);
            verifyNoInteractions(jwtUtils);
        }

        @Test
        @DisplayName("Empty Authorization header value — passes through")
        void emptyAuthHeader_passesThroughWithoutJwtValidation() throws Exception {
            MockHttpServletRequest request = requestFor("/api/secure/data");
            request.addHeader("Authorization", "");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            filter.doFilterInternal(request, response, chain);

            verify(chain).doFilter(request, response);
            verifyNoInteractions(jwtUtils);
        }

        @Test
        @DisplayName("'Bearer ' with only spaces after — jwtUtils still gets called (empty token string)")
        void bearerWithOnlySpaces_jwtValidationAttempted() throws Exception {
            MockHttpServletRequest request = requestFor("/api/secure/data");
            request.addHeader("Authorization", "Bearer    ");
            // The token extracted is "   " (3 spaces after substring(7))
            doThrow(new MalformedJwtException("empty"))
                    .when(jwtUtils).validateTokenAndThrow(anyString());
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            filter.doFilterInternal(request, response, chain);

            // JwtException catch → 401 with INVALID_TOKEN, chain NOT called
            verify(chain, never()).doFilter(any(), any());
            assertEquals(HttpServletResponse.SC_UNAUTHORIZED, response.getStatus());
            assertJsonError(response, "INVALID_TOKEN");
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Valid token — regular session token
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Valid regular token (with sessionId)")
    class ValidRegularToken {

        @Test
        @DisplayName("Valid token + active session — sets ROLE authority in SecurityContext, calls chain")
        void validToken_activeSession_setsAuthority() throws Exception {
            MockHttpServletRequest request = bearerRequest("/api/secure/data", "valid.jwt.token");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            doNothing().when(jwtUtils).validateTokenAndThrow("valid.jwt.token");
            when(jwtUtils.getUserIdFromToken("valid.jwt.token")).thenReturn("user-1");
            when(jwtUtils.getRoleFromToken("valid.jwt.token")).thenReturn("STUDENT");
            when(jwtUtils.getSessionIdFromToken("valid.jwt.token")).thenReturn("sess-abc");
            when(jwtUtils.isTempToken("valid.jwt.token")).thenReturn(false);

            SessionEntity session = activeSession("sess-abc", "user-1");
            when(sessionRepository.findById("sess-abc")).thenReturn(Optional.of(session));
            when(userRepository.findById("user-1")).thenReturn(Optional.of(
                    new com.barath.gceshostelserver.data.entity.StudentEntity(
                            "user-1", "Student", "hash", "CSE", 2, "MALE",
                            false, "STUDENT", true, "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>())));

            filter.doFilterInternal(request, response, chain);

            // Chain must continue
            verify(chain).doFilter(request, response);
            // SecurityContext must have the user set
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            assertNotNull(auth, "Authentication must be set in SecurityContext");
            assertEquals("user-1", auth.getPrincipal());
            assertTrue(auth.getAuthorities().stream()
                            .anyMatch(a -> a.getAuthority().equals("STUDENT")),
                    "Authority 'STUDENT' must be present");
            // No 401 written
            assertEquals(200, response.getStatus());
        }

        @Test
        @DisplayName("Valid token + admin role — authority is ADMIN in SecurityContext")
        void validToken_adminRole_setsAdminAuthority() throws Exception {
            MockHttpServletRequest request = bearerRequest("/api/admin/users", "admin.jwt.token");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            doNothing().when(jwtUtils).validateTokenAndThrow(anyString());
            when(jwtUtils.getUserIdFromToken(anyString())).thenReturn("admin-1");
            when(jwtUtils.getRoleFromToken(anyString())).thenReturn("ADMIN");
            when(jwtUtils.getSessionIdFromToken(anyString())).thenReturn("sess-admin");
            when(jwtUtils.isTempToken(anyString())).thenReturn(false);
            when(sessionRepository.findById("sess-admin")).thenReturn(Optional.of(activeSession("sess-admin", "admin-1")));
            when(userRepository.findById("admin-1")).thenReturn(Optional.of(
                    new com.barath.gceshostelserver.data.entity.StaffEntity(
                            "admin-1", "Admin", "hash", "ADMIN", null, null, null)));

            filter.doFilterInternal(request, response, chain);

            verify(chain).doFilter(request, response);
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            assertTrue(auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ADMIN")));
        }

        @Test
        @DisplayName("Valid token + revoked session (isActive=false) — 401 SESSION_REVOKED, chain not called")
        void validToken_revokedSession_returns401SessionRevoked() throws Exception {
            MockHttpServletRequest request = bearerRequest("/api/secure/data", "valid.jwt.token");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            doNothing().when(jwtUtils).validateTokenAndThrow(anyString());
            when(jwtUtils.getUserIdFromToken(anyString())).thenReturn("user-1");
            when(jwtUtils.getRoleFromToken(anyString())).thenReturn("STUDENT");
            when(jwtUtils.getSessionIdFromToken(anyString())).thenReturn("sess-revoked");
            when(jwtUtils.isTempToken(anyString())).thenReturn(false);

            // Build a revoked session — isActive=false passed directly to constructor
            SessionEntity revokedSession = new SessionEntity(
                    "sess-revoked", "user-1", "device-123",
                    "placeholder-token",
                    false,                          // isActive = false (revoked)
                    LocalDateTime.now().minusHours(1),
                    LocalDateTime.now()
            );
            when(sessionRepository.findById("sess-revoked")).thenReturn(Optional.of(revokedSession));

            filter.doFilterInternal(request, response, chain);

            verify(chain, never()).doFilter(any(), any());
            assertEquals(HttpServletResponse.SC_UNAUTHORIZED, response.getStatus());
            assertJsonError(response, "SESSION_REVOKED");
            assertNull(SecurityContextHolder.getContext().getAuthentication());
        }

        @Test
        @DisplayName("Valid token + session not found in DB — 401 SESSION_REVOKED, chain not called")
        void validToken_sessionNotFound_returns401SessionRevoked() throws Exception {
            MockHttpServletRequest request = bearerRequest("/api/secure/data", "valid.jwt.token");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            doNothing().when(jwtUtils).validateTokenAndThrow(anyString());
            when(jwtUtils.getUserIdFromToken(anyString())).thenReturn("user-1");
            when(jwtUtils.getRoleFromToken(anyString())).thenReturn("STUDENT");
            when(jwtUtils.getSessionIdFromToken(anyString())).thenReturn("sess-ghost");
            when(jwtUtils.isTempToken(anyString())).thenReturn(false);
            when(sessionRepository.findById("sess-ghost")).thenReturn(Optional.empty());

            filter.doFilterInternal(request, response, chain);

            verify(chain, never()).doFilter(any(), any());
            assertEquals(HttpServletResponse.SC_UNAUTHORIZED, response.getStatus());
            assertJsonError(response, "SESSION_REVOKED");
        }

        @Test
        @DisplayName("Valid token with no sessionId claim — falls through to warn branch, sets auth, chain called")
        void validToken_noSessionId_setsAuthAndContinues() throws Exception {
            // The filter has a fallback branch: valid JWT but no sessionId — logs a warning,
            // still sets authentication (legacy/API-key style tokens).
            MockHttpServletRequest request = bearerRequest("/api/secure/data", "no-session.jwt.token");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            doNothing().when(jwtUtils).validateTokenAndThrow(anyString());
            when(jwtUtils.getUserIdFromToken(anyString())).thenReturn("user-2");
            when(jwtUtils.getRoleFromToken(anyString())).thenReturn("MAINTAINER");
            when(jwtUtils.getSessionIdFromToken(anyString())).thenReturn(null); // no sessionId
            when(jwtUtils.isTempToken(anyString())).thenReturn(false);
            when(userRepository.findById("user-2")).thenReturn(Optional.of(
                    new com.barath.gceshostelserver.data.entity.StaffEntity(
                            "user-2", "Maintainer", "hash", "MAINTAINER", null, null, null)));

            filter.doFilterInternal(request, response, chain);

            verify(chain).doFilter(request, response);
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            assertNotNull(auth);
            assertEquals("user-2", auth.getPrincipal());
            assertTrue(auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("MAINTAINER")));
            // Session repo must NOT be consulted when sessionId is null
            verifyNoInteractions(sessionRepository);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Temp token
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Temp token (isTempToken=true)")
    class TempToken {

        @Test
        @DisplayName("Valid temp token on onboarding route — sets 'TEMP' authority, chain called, session NOT checked")
        void validTempToken_setsTempAuthority_sessionNotChecked() throws Exception {
            MockHttpServletRequest request = bearerRequest("/api/auth/onboarding/complete", "temp.jwt.token");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            doNothing().when(jwtUtils).validateTokenAndThrow(anyString());
            when(jwtUtils.getUserIdFromToken(anyString())).thenReturn("user-3");
            when(jwtUtils.getRoleFromToken(anyString())).thenReturn("STUDENT");
            when(jwtUtils.getSessionIdFromToken(anyString())).thenReturn(null);
            when(jwtUtils.isTempToken(anyString())).thenReturn(true); // <<< temp

            filter.doFilterInternal(request, response, chain);

            verify(chain).doFilter(request, response);
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            assertNotNull(auth);
            assertEquals("user-3", auth.getPrincipal());
            assertTrue(auth.getAuthorities().stream()
                            .anyMatch(a -> a.getAuthority().equals("TEMP")),
                    "Temp token must set 'TEMP' authority, not the user's role");
            // Critical: session repo must not be hit for temp tokens
            verifyNoInteractions(sessionRepository);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Expired token
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Expired token")
    class ExpiredToken {

        @Test
        @DisplayName("ExpiredJwtException from validateTokenAndThrow — 401 TOKEN_EXPIRED, chain not called")
        void expiredJwt_returns401TokenExpired() throws Exception {
            MockHttpServletRequest request = bearerRequest("/api/secure/data", "expired.jwt.token");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            doThrow(new ExpiredJwtException(null, null, "Token expired"))
                    .when(jwtUtils).validateTokenAndThrow("expired.jwt.token");

            filter.doFilterInternal(request, response, chain);

            verify(chain, never()).doFilter(any(), any());
            assertEquals(HttpServletResponse.SC_UNAUTHORIZED, response.getStatus());
            assertJsonError(response, "TOKEN_EXPIRED");
            assertEquals("application/json", response.getContentType());
            assertNull(SecurityContextHolder.getContext().getAuthentication(),
                    "SecurityContext must be empty after expired token rejection");
        }

        @Test
        @DisplayName("Expired token response body contains the expected message text")
        void expiredJwt_responseMessage_containsExpectedText() throws Exception {
            MockHttpServletRequest request = bearerRequest("/api/secure/data", "expired.jwt.token");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            doThrow(new ExpiredJwtException(null, null, "Token expired"))
                    .when(jwtUtils).validateTokenAndThrow(anyString());

            filter.doFilterInternal(request, response, chain);

            String body = response.getContentAsString();
            assertTrue(body.contains("Access token has expired"),
                    "Response body must describe the expired token, got: " + body);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Invalid / malformed token
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Invalid / malformed token")
    class InvalidToken {

        @Test
        @DisplayName("MalformedJwtException — 401 INVALID_TOKEN, chain not called")
        void malformedJwt_returns401InvalidToken() throws Exception {
            MockHttpServletRequest request = bearerRequest("/api/secure/data", "not.a.valid.jwt");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            doThrow(new MalformedJwtException("malformed"))
                    .when(jwtUtils).validateTokenAndThrow("not.a.valid.jwt");

            filter.doFilterInternal(request, response, chain);

            verify(chain, never()).doFilter(any(), any());
            assertEquals(HttpServletResponse.SC_UNAUTHORIZED, response.getStatus());
            assertJsonError(response, "INVALID_TOKEN");
        }

        @Test
        @DisplayName("Generic JwtException (e.g. wrong signature) — 401 INVALID_TOKEN, chain not called")
        void wrongSignatureJwt_returns401InvalidToken() throws Exception {
            MockHttpServletRequest request = bearerRequest("/api/secure/data", "wrong.sig.token");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            doThrow(new JwtException("invalid signature"))
                    .when(jwtUtils).validateTokenAndThrow("wrong.sig.token");

            filter.doFilterInternal(request, response, chain);

            verify(chain, never()).doFilter(any(), any());
            assertEquals(HttpServletResponse.SC_UNAUTHORIZED, response.getStatus());
            assertJsonError(response, "INVALID_TOKEN");
            assertNull(SecurityContextHolder.getContext().getAuthentication());
        }

        @Test
        @DisplayName("Random garbage string as Bearer token — 401 INVALID_TOKEN, chain not called")
        void garbageToken_returns401InvalidToken() throws Exception {
            MockHttpServletRequest request = bearerRequest("/api/secure/data", "GARBAGE_NOT_A_JWT");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            doThrow(new MalformedJwtException("bad token"))
                    .when(jwtUtils).validateTokenAndThrow("GARBAGE_NOT_A_JWT");

            filter.doFilterInternal(request, response, chain);

            verify(chain, never()).doFilter(any(), any());
            assertEquals(HttpServletResponse.SC_UNAUTHORIZED, response.getStatus());
        }

        @Test
        @DisplayName("Invalid token — SecurityContext stays empty (no partial auth state)")
        void invalidToken_securityContextRemainsEmpty() throws Exception {
            MockHttpServletRequest request = bearerRequest("/api/secure/data", "invalid.jwt");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            doThrow(new JwtException("bad"))
                    .when(jwtUtils).validateTokenAndThrow(anyString());

            filter.doFilterInternal(request, response, chain);

            assertNull(SecurityContextHolder.getContext().getAuthentication(),
                    "SecurityContext must NOT be populated after an invalid token");
        }

        @Test
        @DisplayName("Invalid token — session repository is never consulted")
        void invalidToken_sessionRepositoryNotTouched() throws Exception {
            MockHttpServletRequest request = bearerRequest("/api/secure/data", "bad.token");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            doThrow(new JwtException("bad"))
                    .when(jwtUtils).validateTokenAndThrow(anyString());

            filter.doFilterInternal(request, response, chain);

            verifyNoInteractions(sessionRepository);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Response format assertions
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Error response format")
    class ErrorResponseFormat {

        @Test
        @DisplayName("401 response has Content-Type: application/json")
        void errorResponse_hasJsonContentType() throws Exception {
            MockHttpServletRequest request = bearerRequest("/api/data", "expired.token");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            doThrow(new ExpiredJwtException(null, null, "expired"))
                    .when(jwtUtils).validateTokenAndThrow(anyString());

            filter.doFilterInternal(request, response, chain);

            assertEquals("application/json", response.getContentType());
        }

        @Test
        @DisplayName("401 response body is valid JSON with 'code' and 'message' fields")
        void errorResponse_bodyContainsBothFields() throws Exception {
            MockHttpServletRequest request = bearerRequest("/api/data", "bad.token");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            doThrow(new JwtException("bad"))
                    .when(jwtUtils).validateTokenAndThrow(anyString());

            filter.doFilterInternal(request, response, chain);

            String body = response.getContentAsString();
            assertTrue(body.contains("\"code\""),
                    "Response JSON must contain 'code' field, got: " + body);
            assertTrue(body.contains("\"message\""),
                    "Response JSON must contain 'message' field, got: " + body);
        }

        @Test
        @DisplayName("SESSION_REVOKED response has correct 401 status and JSON code")
        void sessionRevokedResponse_correctStatusAndCode() throws Exception {
            MockHttpServletRequest request = bearerRequest("/api/data", "valid.token");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            doNothing().when(jwtUtils).validateTokenAndThrow(anyString());
            when(jwtUtils.getUserIdFromToken(anyString())).thenReturn("u-1");
            when(jwtUtils.getRoleFromToken(anyString())).thenReturn("STUDENT");
            when(jwtUtils.getSessionIdFromToken(anyString())).thenReturn("sess-1");
            when(jwtUtils.isTempToken(anyString())).thenReturn(false);
            when(sessionRepository.findById("sess-1")).thenReturn(Optional.empty());

            filter.doFilterInternal(request, response, chain);

            assertEquals(401, response.getStatus());
            assertTrue(response.getContentAsString().contains("SESSION_REVOKED"));
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Unexpected runtime exceptions
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Unexpected runtime exceptions in filter")
    class RuntimeExceptions {

        @Test
        @DisplayName("Unexpected exception (not JwtException) in validation — caught by outer catch, chain still called")
        void unexpectedExceptionInValidation_outerCatchSwallows_chainStillCalled() throws Exception {
            // The outer try/catch in doFilterInternal swallows non-JWT/non-Servlet exceptions
            // and still calls filterChain.doFilter(). This verifies the fallback behaviour.
            MockHttpServletRequest request = bearerRequest("/api/data", "token");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            doThrow(new RuntimeException("unexpected NPE or similar"))
                    .when(jwtUtils).validateTokenAndThrow(anyString());

            // Filter swallows the RuntimeException in the outer catch block
            assertDoesNotThrow(() -> filter.doFilterInternal(request, response, chain));

            // After outer catch, filterChain.doFilter() IS called (line 114 in filter)
            verify(chain).doFilter(request, response);
        }

        @Test
        @DisplayName("FilterChain.doFilter() throwing ServletException — propagates out of filter")
        void filterChainThrowsServletException_propagatesOut() throws Exception {
            MockHttpServletRequest request = requestFor("/api/no-header");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);
            doThrow(new ServletException("downstream failure"))
                    .when(chain).doFilter(any(), any());

            assertThrows(ServletException.class,
                    () -> filter.doFilterInternal(request, response, chain));
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // SecurityContext isolation
    // ─────────────────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("SecurityContext isolation between requests")
    class SecurityContextIsolation {

        @Test
        @DisplayName("Two consecutive requests with different tokens get independent contexts")
        void twoConsecutiveRequests_independentSecurityContexts() throws Exception {
            // First request — STUDENT
            MockHttpServletRequest req1 = bearerRequest("/api/data", "student.token");
            MockHttpServletResponse res1 = new MockHttpServletResponse();
            FilterChain chain1 = mock(FilterChain.class);

            doNothing().when(jwtUtils).validateTokenAndThrow("student.token");
            when(jwtUtils.getUserIdFromToken("student.token")).thenReturn("student-1");
            when(jwtUtils.getRoleFromToken("student.token")).thenReturn("STUDENT");
            when(jwtUtils.getSessionIdFromToken("student.token")).thenReturn(null);
            when(jwtUtils.isTempToken("student.token")).thenReturn(false);
            com.barath.gceshostelserver.data.entity.StudentEntity studentUser =
                    new com.barath.gceshostelserver.data.entity.StudentEntity(
                            "student-1", "Student", "hash", "CSE", 2, "MALE",
                            false, "STUDENT", true, "STANDARD", new java.util.HashSet<>(), new java.util.HashSet<>());
            when(userRepository.findById("student-1")).thenReturn(Optional.of(studentUser));

            filter.doFilterInternal(req1, res1, chain1);
            assertEquals("student-1", SecurityContextHolder.getContext().getAuthentication().getPrincipal());

            // Simulate between-request context clear (as the Spring security framework does)
            SecurityContextHolder.clearContext();

            // Second request — ADMIN
            MockHttpServletRequest req2 = bearerRequest("/api/admin", "admin.token");
            MockHttpServletResponse res2 = new MockHttpServletResponse();
            FilterChain chain2 = mock(FilterChain.class);

            doNothing().when(jwtUtils).validateTokenAndThrow("admin.token");
            when(jwtUtils.getUserIdFromToken("admin.token")).thenReturn("admin-1");
            when(jwtUtils.getRoleFromToken("admin.token")).thenReturn("ADMIN");
            when(jwtUtils.getSessionIdFromToken("admin.token")).thenReturn(null);
            when(jwtUtils.isTempToken("admin.token")).thenReturn(false);
            com.barath.gceshostelserver.data.entity.StaffEntity adminUser =
                    new com.barath.gceshostelserver.data.entity.StaffEntity(
                            "admin-1", "Admin", "hash", "ADMIN", null, null, null);
            when(userRepository.findById("admin-1")).thenReturn(Optional.of(adminUser));

            filter.doFilterInternal(req2, res2, chain2);
            Authentication auth2 = SecurityContextHolder.getContext().getAuthentication();
            assertEquals("admin-1", auth2.getPrincipal());
            assertTrue(auth2.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ADMIN")));
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Helpers
    // ─────────────────────────────────────────────────────────────────────────

    /** Creates a request to the given URI with no Authorization header. */
    private MockHttpServletRequest requestFor(String uri) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI(uri);
        return request;
    }

    /** Creates a request with a {@code Authorization: Bearer <token>} header. */
    private MockHttpServletRequest bearerRequest(String uri, String token) {
        MockHttpServletRequest request = requestFor(uri);
        request.addHeader("Authorization", "Bearer " + token);
        return request;
    }

    /**
     * Builds an active {@link SessionEntity} for testing.
     * SessionEntity has all-default constructor available from Kotlin.
     */
    private SessionEntity activeSession(String sessionId, String userId) {
        return new SessionEntity(
                sessionId,
                userId,
                "device-123",
                "placeholder-access-token",
                true,
                LocalDateTime.now().minusHours(1),
                LocalDateTime.now()
        );
    }

    /**
     * Asserts that the response body JSON contains the given error code.
     * Intentionally avoids exact-match on timestamps or formatting.
     */
    private void assertJsonError(MockHttpServletResponse response, String expectedCode) throws Exception {
        String body = response.getContentAsString();
        assertTrue(body.contains("\"" + expectedCode + "\""),
                "Expected error code '" + expectedCode + "' in response body, got: " + body);
    }
}
